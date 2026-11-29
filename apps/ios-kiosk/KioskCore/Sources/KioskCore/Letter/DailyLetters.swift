/// Ano's daily letter (port of Android's `DailyLetters`; docs/decisions.md, "The daily
/// letter, written on the device at night and sent in the morning"):
/// - every note of the day is `keep`t on the kiosk only (`store`);
/// - once the room has been dark (the room's night) for `LetterConfig.darkSettleMillis`,
///   from `LetterConfig.nightWriteFrom` on, Ano writes one letter from that day's notes
///   (`author`; a day without notes gets `quietDayLetter`); if the room never goes dark, at
///   `LetterConfig.latestWrite`. The notes are then deleted, and only the letter is kept;
/// - the finished letter carries the scene of Ano's illustration (`scenes`, from its text
///   only; the quiet day gets none). A scene that cannot be written only costs the picture;
/// - when the room is light again the next morning, the letter goes out (`outbox`) with the
///   morning's time (`upAt`: debug builds may report the debug clock's); still waiting at
///   `LetterConfig.sendDeadline` the next day, it goes out anyway, without one.
///
/// A letter that could not be written or sent is tried again after `retryMillis`. Each day
/// gets one letter; the debug `writeNow` and `sendNow` skip the rules. `sent` counts the
/// letters delivered since the kiosk started (Ano then posts one into the mailbox in the room).
///
/// `run(phases:)` follows the room's phase and the clock. The same steps are callable one by
/// one (`start`, `phaseChanged`, `checkDue`, `settled`), so the tests drive the clock by hand.
/// The store's read-modify-write steps and the model calls run one at a time (`withLock`, as
/// Android's mutex); a send never holds it, so a send waiting for the household keeps nothing
/// else out but other sends.
public actor DailyLetters {
    let store: any LetterStore
    let author: any LetterAuthor
    /// Nil: letters carry no scene (no illustration).
    let scenes: (any SceneAuthor)?
    /// Nil: letters are written and kept, never sent.
    let outbox: (any LetterOutbox)?
    let schedule: LetterSchedule
    let clock: @Sendable () -> Int64
    /// The morning time reported with the letter (`DailyLetter.upAtMillis`) for a morning seen
    /// at the real time given: itself, or in debug builds the debug clock's time
    /// (`DebugClock`). Never used for the rules or any other time.
    let upAt: @Sendable (Int64) -> Int64
    let checkIntervalMillis: Int64
    let retryMillis: Int64
    let sleep: @Sendable (Int64) async throws -> Void
    /// Never gets a note's text; the letter's text only where the caller allows it (`onWritten`).
    let log: @Sendable (String, (any Error)?) -> Void
    /// Called with each letter written (debug builds log its text for prompt work).
    let onWritten: @Sendable (DailyLetter) -> Void

    /// The debug line's state: counts and days, never a note's or the letter's text.
    public private(set) var status = LetterStatus()

    /// How many letters were delivered to the family since the kiosk started (0 at start; one
    /// more with each send that succeeded: the morning's, the 09:00 one, a retry, debug
    /// `sendNow`). A count, not an event, so a late reader still sees a send.
    public private(set) var sent = 0

    /// Every change of `status` or `sent`, in order (one reader: the kiosk's model).
    public nonisolated let progress: AsyncStream<LetterProgress>
    private let progressContinuation: AsyncStream<LetterProgress>.Continuation

    private var lastPhase: RoomPhase?
    /// When the current night started; nil by day. It has settled `darkSettleMillis` later.
    private var nightStartedAt: Int64?
    var nextWriteAtMillis: Int64 = 0
    var nextSendAtMillis: Int64 = 0
    var sending = false
    private var locked = false
    private var lockWaiters: [CheckedContinuation<Void, Never>] = []
    private var work: [Int: Task<Void, Never>] = [:]
    private var nextWorkId = 0

    public init(
        store: any LetterStore,
        author: any LetterAuthor,
        scenes: (any SceneAuthor)? = nil,
        outbox: (any LetterOutbox)?,
        schedule: LetterSchedule = LetterSchedule(),
        clock: @escaping @Sendable () -> Int64 = { currentTimeMillis() },
        upAt: @escaping @Sendable (Int64) -> Int64 = { $0 },
        checkIntervalMillis: Int64 = letterCheckIntervalMillis,
        retryMillis: Int64 = letterRetryMillis,
        sleep: @escaping @Sendable (Int64) async throws -> Void = { try await Task.sleep(for: .milliseconds(max(0, $0))) },
        log: @escaping @Sendable (String, (any Error)?) -> Void = { _, _ in },
        onWritten: @escaping @Sendable (DailyLetter) -> Void = { _ in }
    ) {
        self.store = store
        self.author = author
        self.scenes = scenes
        self.outbox = outbox
        self.schedule = schedule
        self.clock = clock
        self.upAt = upAt
        self.checkIntervalMillis = checkIntervalMillis
        self.retryMillis = retryMillis
        self.sleep = sleep
        self.log = log
        self.onWritten = onWritten
        (progress, progressContinuation) = AsyncStream.makeStream(of: LetterProgress.self, bufferingPolicy: .bufferingNewest(16))
    }

    deinit {
        progressContinuation.finish()
    }

    /// Keeps `entry` as one of the day's notes, sent to the family or not. Never throws.
    public func keep(_ entry: CaptionEntry) {
        do {
            try store.addNote(entry.toDayNote())
            try refreshStatus()
        } catch {
            log("A note could not be kept for the letter", error)
        }
    }

    /// Follows the room's `phases` (night and morning) and the clock until cancelled.
    public func run(phases: AsyncStream<RoomPhase>) async {
        await start()
        await withTaskGroup(of: Void.self) { group in
            group.addTask { await self.followRoom(phases) }
            group.addTask { await self.followClock() }
        }
    }

    /// Reads the kept state for the debug line (done first by `run`).
    public func start() async {
        _ = await guarded("The letter state could not be read") { try refreshStatus() }
    }

    /// The room's phase: night starts the dark settle; day after a night is the morning, and
    /// the waiting letter goes out. A repeated phase changes nothing.
    public func phaseChanged(_ phase: RoomPhase) {
        guard phase != lastPhase else { return }
        let wasNight = lastPhase == .night
        lastPhase = phase
        if phase == .night {
            nightStartedAt = clock()
            return
        }
        nightStartedAt = nil
        if wasNight {
            let morningAt = clock()
            launch { await self.onMorning(morningAt) }
        }
    }

    /// The clock's part: a write that is due (settled night, latest time, a retry), and a send that is.
    public func checkDue() async {
        _ = await guarded("The letter check failed") {
            try await withLock { try await writeIfDue() }
            if try sendDue() { launchSend() }
        }
    }

    /// Debug: the letter now, from today's notes so far, even if today has one already. Never throws.
    @discardableResult
    public func writeNow() async -> Bool {
        await guarded("The letter could not be written now") {
            try await withLock {
                let now = clock()
                return try await write(day: schedule.dayOf(now), nowMillis: now)
            }
        } ?? false
    }

    /// Until the work started meanwhile (a morning, a send) is done.
    public func settled() async {
        while let task = work.values.first {
            await task.value
        }
    }

    // MARK: - Room and clock

    private func followRoom(_ phases: AsyncStream<RoomPhase>) async {
        var settle: Task<Void, Never>?
        for await phase in phases {
            guard phase != lastPhase else { continue }
            settle?.cancel()
            phaseChanged(phase)
            settle = phase == .night ? wakeWhenSettled() : nil
        }
        settle?.cancel()
    }

    /// The night's write is checked the moment it has settled, not at the next minute.
    private func wakeWhenSettled() -> Task<Void, Never> {
        let wait = schedule.config.darkSettleMillis
        let sleep = self.sleep
        return Task {
            do { try await sleep(wait) } catch { return }
            await self.checkDue()
        }
    }

    private func followClock() async {
        while !Task.isCancelled {
            await checkDue()
            do { try await sleep(checkIntervalMillis) } catch { return }
        }
    }

    private func onMorning(_ morningAtMillis: Int64) async {
        let due = await guarded("The morning could not be noted for the letter") {
            try await withLock { () -> Bool in
                let state = try store.state()
                guard let pending = state.pending, schedule.morningSends(morningAtMillis: morningAtMillis, letterDay: pending.day) else {
                    return false
                }
                if pending.upAtMillis == nil { try store.saveState(state.with(pending: pending.with(upAtMillis: upAt(morningAtMillis)))) }
                return true
            }
        }
        if due == true {
            nextSendAtMillis = 0
            launchSend()
        }
    }

    /// When the current night settled (`darkSettleMillis` after it started); nil by day and before then.
    private func nightSettledAt(_ now: Int64) -> Int64? {
        guard let started = nightStartedAt else { return nil }
        let settled = started + schedule.config.darkSettleMillis
        return now >= settled ? settled : nil
    }

    // MARK: - Writing

    /// Under `withLock`.
    private func writeIfDue() async throws {
        let now = clock()
        if now < nextWriteAtMillis { return }
        let writtenDay = try store.state().writtenDay
        let nightDay = nightSettledAt(now).flatMap { schedule.nightWriteDay(settledAtMillis: $0, writtenDay: writtenDay) }
        guard let day = nightDay ?? schedule.latestWriteDue(nowMillis: now, writtenDay: writtenDay) else { return }
        _ = try await write(day: day, nowMillis: now)
    }

    /// Under `withLock`. Writes the letter of `day` from that day's notes, keeps it as the one
    /// waiting, and deletes the notes up to that day. Returns whether it was written.
    private func write(day: LocalDate, nowMillis: Int64) async throws -> Bool {
        let notes = try store.notes()
        let dayNotes = stablySorted(notes.filter { schedule.dayOf($0.capturedAtMillis) == day }, by: \.capturedAtMillis)
        let draft: LetterDraft
        do {
            draft = dayNotes.isEmpty ? LetterDraft(text: quietDayLetter, source: .onDevice) : try await author.write(notes: dayNotes)
        } catch {
            if isCancellation(error) { throw error }
            nextWriteAtMillis = nowMillis + retryMillis
            fail("The letter for \(day) could not be written; trying again later", error)
            return false
        }
        let scene = dayNotes.isEmpty || draft.text == quietDayLetter ? nil : try await sceneOf(day, draft.text)
        let letter = DailyLetter(day: day, text: draft.text, source: draft.source, writtenAtMillis: clock(), upAtMillis: nil, scene: scene)
        let state = try store.state()
        if let replaced = state.pending, replaced.day != day {
            log("The unsent letter for \(replaced.day) is replaced by the one for \(day)", nil)
        }
        try store.saveState(state.with(writtenDay: day, pending: letter))
        try store.removeNotes(Set(notes.filter { !(schedule.dayOf($0.capturedAtMillis) > day) }.map(\.id)))
        nextWriteAtMillis = 0
        let sceneNote = scene == nil ? "no scene" : "with a scene"
        log("Letter for \(day) written (\(letter.source.rawValue), from \(dayNotes.count) notes, \(letter.text.kotlinLength) chars, \(sceneNote))", nil)
        onWritten(letter)
        setStatus(status.with(error: nil))
        try refreshStatus()
        return true
    }

    /// The finished letter's scene, or nil: no scene, or none could be written (logged, never shown as an error).
    private func sceneOf(_ day: LocalDate, _ letterText: String) async throws -> LetterScene? {
        guard let scenes else { return nil }
        do {
            return try await scenes.describe(letterText: letterText)
        } catch {
            if isCancellation(error) { throw error }
            log("No scene for the letter for \(day); the letter goes without a picture", error)
            return nil
        }
    }

    // MARK: - Support

    func refreshStatus() throws {
        let state = try store.state()
        let notes = try store.notes().count
        setStatus(LetterStatus(
            notes: notes,
            waitingDay: state.pending?.day,
            waitingSource: state.pending?.source,
            sentDay: state.lastSentDay,
            error: status.error
        ))
    }

    func setStatus(_ next: LetterStatus) {
        guard next != status else { return }
        status = next
        progressContinuation.yield(LetterProgress(status: status, sent: sent))
    }

    func countSent() {
        sent += 1
        progressContinuation.yield(LetterProgress(status: status, sent: sent))
    }

    func fail(_ message: String, _ error: any Error) {
        log(message, error)
        setStatus(status.with(error: describeError(error)))
    }

    /// Runs `block`; any failure but cancellation is logged and shown, and gives nil.
    func guarded<T>(_ message: String, _ block: () async throws -> T) async -> T? {
        do {
            return try await block()
        } catch {
            if !isCancellation(error) { fail(message, error) }
            return nil
        }
    }

    /// One step at a time over the store and the models (Android's mutex), in arrival order.
    func withLock<T>(_ body: () async throws -> T) async rethrows -> T {
        if locked {
            await withCheckedContinuation { lockWaiters.append($0) }
        } else {
            locked = true
        }
        defer { unlock() }
        return try await body()
    }

    private func unlock() {
        if lockWaiters.isEmpty {
            locked = false
        } else {
            lockWaiters.removeFirst().resume()
        }
    }

    /// Starts `operation` beside the caller (the morning's work, a send); `settled` waits for it.
    func launch(_ operation: @escaping @Sendable () async -> Void) {
        let id = nextWorkId
        nextWorkId += 1
        work[id] = Task {
            await operation()
            self.finished(id)
        }
    }

    private func finished(_ id: Int) {
        work[id] = nil
    }

    func isCancellation(_ error: any Error) -> Bool {
        error is CancellationError || Task.isCancelled
    }
}
