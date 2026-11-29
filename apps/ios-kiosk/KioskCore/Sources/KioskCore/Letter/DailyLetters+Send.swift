/// Sending the waiting letter (the rest of Android's `DailyLetters`).
extension DailyLetters {

    /// Debug: the waiting letter goes out now, as if the morning were now (if it has no morning yet). Never throws.
    @discardableResult
    public func sendNow() async -> Bool {
        let ready = await guarded("The letter could not be sent now") {
            try await withLock { () -> Bool in
                let state = try store.state()
                guard let pending = state.pending else { return false }
                if pending.upAtMillis == nil { try store.saveState(state.with(pending: pending.with(upAtMillis: upAt(clock())))) }
                return true
            }
        }
        guard ready == true else {
            log("No letter is waiting to be sent", nil)
            return false
        }
        guard !sending else {
            log("The letter is already on its way", nil)
            return false
        }
        sending = true
        defer { sending = false }
        return await sendPending()
    }

    /// True when the waiting letter is due: it has its morning, or its deadline has passed (and no retry is pending).
    func sendDue() throws -> Bool {
        guard let pending = try store.state().pending else { return false }
        let now = clock()
        return now >= nextSendAtMillis && (pending.upAtMillis != nil || schedule.deadlinePassed(nowMillis: now, letterDay: pending.day))
    }

    /// One send at a time; a send waiting for the household keeps the others out.
    func launchSend() {
        guard outbox != nil, !sending else { return }
        sending = true
        launch { await self.sendAndRelease() }
    }

    private func sendAndRelease() async {
        _ = await sendPending()
        sending = false
    }

    /// Sends the waiting letter; once delivered it is no longer kept (unless a newer one
    /// replaced it meanwhile). Never throws: a failure is logged and shown.
    private func sendPending() async -> Bool {
        await guarded("The letter could not be sent") { try await sendPendingOrThrow() } ?? false
    }

    private func sendPendingOrThrow() async throws -> Bool {
        guard let outbox, let letter = try store.state().pending else { return false }
        do {
            try await outbox.send(letter)
        } catch {
            if isCancellation(error) { throw error }
            nextSendAtMillis = clock() + retryMillis
            fail("The letter for \(letter.day) could not be sent; trying again later", error)
            return false
        }
        try await withLock {
            let state = try store.state()
            let stillWaiting = state.pending.flatMap { $0.day == letter.day && $0.writtenAtMillis == letter.writtenAtMillis ? nil : $0 }
            try store.saveState(state.with(pending: stillWaiting, lastSentDay: letter.day))
        }
        log("Letter for \(letter.day) sent (\(letter.upAtMillis == nil ? "no morning seen" : "with the morning"))", nil)
        setStatus(status.with(error: nil))
        try refreshStatus()
        countSent()
        return true
    }
}
