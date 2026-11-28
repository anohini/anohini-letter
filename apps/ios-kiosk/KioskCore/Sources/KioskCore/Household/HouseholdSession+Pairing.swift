import Foundation

/// What wakes the pairing loop: a new family count, or "Show pairing code" opening/closing.
enum PairingInput: Sendable {
    case familyCount(Int)
    case extraPairingChanged
}

/// The inputs one `showPairing` run was started for.
private struct PairingKey: Equatable {
    let count: Int
    let extra: ExtraPairingRequest?
}

public struct FamilyMemberListenerEndedError: Error, LocalizedError {
    public var errorDescription: String? {
        "The family member listener ended unexpectedly."
    }
}

extension HouseholdSession {

    /// Android's `combine(count, extraPairing).collectLatest { showPairing(...) }`: every new
    /// (count, extra) pair cancels the running `showPairing` and starts a fresh one. Returns
    /// only when cancelled; throws when the listener or a `showPairing` run fails.
    func observePairing(householdId: String, uid: String) async throws {
        let (inputs, continuation) = AsyncThrowingStream.makeStream(of: PairingInput.self, throwing: (any Error).self)
        pairingInputs = continuation
        let forwarder = forwardFamilyCounts(repository.familyMemberCount(householdId: householdId), to: continuation)
        var showing: Task<Void, Never>?
        defer {
            forwarder.cancel()
            showing?.cancel()
            pairingInputs = nil
            continuation.finish()
        }
        var latestCount: Int?
        var lastKey: PairingKey?
        for try await input in inputs {
            if case .familyCount(let count) = input { latestCount = count }
            guard let count = latestCount else { continue }
            let key = PairingKey(count: count, extra: extraPairing)
            guard key != lastKey else { continue }
            lastKey = key
            // Not awaited: Firebase calls cannot be cancelled, so a stale run may still be
            // waiting on the network. It checks for cancellation before touching state.
            showing?.cancel()
            showing = Task {
                do {
                    try await self.showPairing(householdId: householdId, uid: uid, count: key.count, extra: key.extra)
                } catch {
                    if !Task.isCancelled { continuation.finish(throwing: error) }
                }
            }
        }
    }

    private func forwardFamilyCounts(
        _ counts: AsyncThrowingStream<Int, any Error>,
        to continuation: AsyncThrowingStream<PairingInput, any Error>.Continuation
    ) -> Task<Void, Never> {
        Task {
            do {
                for try await count in counts {
                    continuation.yield(.familyCount(count))
                }
                if !Task.isCancelled { continuation.finish(throwing: FamilyMemberListenerEndedError()) }
            } catch {
                continuation.finish(throwing: error)
            }
        }
    }

    /// Runs until cancelled by the next member count or extra pairing change.
    private func showPairing(householdId: String, uid: String, count: Int, extra: ExtraPairingRequest?) async throws {
        state = state.withFamilyCount(count)
        if let extra, count > extra.baselineCount {
            // A new phone joined: close "Show pairing code". The loop re-runs without it.
            closeExtraPairing(ifStill: extra)
            return
        }
        state = state.withExtraPairing(extra != nil)
        if let extra {
            try await runUntil(extra.untilMillis) {
                try await self.keepPairingCodeFresh(householdId: householdId, uid: uid)
            }
            if !Task.isCancelled { closeExtraPairing(ifStill: extra) }
        } else if count == 0 {
            try await keepPairingCodeFresh(householdId: householdId, uid: uid)
        } else {
            state = state.withPairingCodeHidden()
        }
    }

    private func closeExtraPairing(ifStill request: ExtraPairingRequest) {
        if extraPairing == request { extraPairing = nil }
    }

    /// Android's `withTimeoutOrNull`: runs `operation` until `deadlineMillis`, then cancels it.
    /// Returns normally at the deadline; rethrows the operation's own failure.
    private func runUntil(
        _ deadlineMillis: Int64,
        _ operation: @escaping @MainActor @Sendable () async throws -> Void
    ) async throws {
        let remaining = deadlineMillis - clock()
        guard remaining > 0 else { return }
        let sleep = self.sleep
        let work = Task { try await operation() }
        let deadline = Task {
            try await sleep(remaining)
            work.cancel()
        }
        defer { deadline.cancel() }
        do {
            try await withTaskCancellationHandler {
                try await work.value
            } onCancel: {
                work.cancel()
            }
        } catch {
            // Cancelled by the deadline (not by our own caller): the timeout, not a failure.
            if work.isCancelled && !Task.isCancelled { return }
            throw error
        }
    }

    /// Issues codes until cancelled (a family member joined, Done, timeout, or shutdown).
    private func keepPairingCodeFresh(householdId: String, uid: String) async throws {
        var current: PairingCode?
        defer {
            // Synchronous, so it runs even while cancelling.
            if let current { repository.deletePairingCode(current.code) }
        }
        while true {
            let next = try await issuePairingCode(
                nextCode: { newCode(clock()) },
                tryCreate: { code in
                    try await repository.createPairingCode(householdId: householdId, kioskUid: uid, code: code)
                }
            )
            if let previous = current { repository.deletePairingCode(previous.code) }
            current = next
            // A code created after cancellation is deleted by `defer` and never shown.
            try Task.checkCancellation()
            state = state.withPairingCode(next)
            try await sleep(next.millisUntilRefresh(nowMillis: clock()))
        }
    }
}
