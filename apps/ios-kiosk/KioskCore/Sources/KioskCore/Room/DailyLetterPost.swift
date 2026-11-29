/// Ano posts the daily letter (port of Android's `DailyLetterPost`; docs/ano-behavior.md,
/// "Daily letter sent (morning)"): once the letter has gone out to the family (`letterSent`),
/// she plays the posting motion (`.letterDone`: she takes the pen, then posts the letter into
/// the mailbox and is back at her desk) at the first moment `allowed` lets her
/// (`mayPostDailyLetter` with the current night, writing and morning state): after the
/// morning's walk-in and stretch, resting at the desk with nothing else going on. The posting
/// counts as a letter in the mailbox like any other, so Nihi comes for it 5 to 10 minutes
/// later (`NihiVisitRunner` counts every posting).
///
/// Letters sent before she could post them make one posting. `waiting` is true from a send
/// until she is asked to post. `allowed` is looked at again whenever the director's state,
/// `waiting` or one of `watching` (the room's night sequence) changes. Main thread (the
/// director is not thread-safe).
public final class DailyLetterPost {
    /// True while a sent letter waits for her to post it.
    public let waiting = RoomSignal(false)

    private let director: AnoDirector
    private let allowed: (AnoState) -> Bool
    private let watching: [RoomObservable]
    private var pending: RoomWait?
    private var running = false
    private var cancelled = false

    public init(director: AnoDirector, allowed: @escaping (AnoState) -> Bool, watching: [RoomObservable] = []) {
        self.director = director
        self.allowed = allowed
        self.watching = watching
    }

    /// The daily letter has gone out to the family: she posts it at the next free moment.
    public func letterSent() {
        waiting.set(true)
    }

    /// Runs until cancelled.
    public func run() {
        guard !running, !cancelled else { return }
        running = true
        awaitLetter()
    }

    public func cancel() {
        cancelled = true
        pending?.cancel()
        pending = nil
    }

    private func awaitLetter() {
        guard !cancelled else { return }
        let waiting = self.waiting
        set(RoomWait.until({ waiting.value }, watching: [waiting]) { [weak self] _ in self?.awaitFree() })
    }

    private func awaitFree() {
        guard !cancelled else { return }
        let director = self.director
        let allowed = self.allowed
        set(RoomWait.until({ allowed(director.value) }, watching: [director.state, waiting] + watching) { [weak self] _ in
            guard let self, !self.cancelled else { return }
            // Nothing happens between this check and the request: Nihi and the wall frame may be
            // waiting for the same free moment, and whoever asks first gets it.
            if self.waiting.value && self.allowed(self.director.value) {
                self.waiting.set(false)
                self.director.request(.letterDone)
            }
            self.awaitLetter()
        })
    }

    /// Keeps `wait` as the pending step, unless it is already over (a later step is pending then).
    private func set(_ wait: RoomWait) {
        if !wait.isDone { pending = wait }
    }
}

/// The daily letter's posting starts only when Nihi's visit could (`mayStartFramePlan` and no
/// request waiting, `AnoState.deferred`: by day, resting at her desk with nothing else asked
/// for, no plan, no note being `writing`) and no night or morning sequence is under way
/// (`inRoomSequence`, `RoomNight.inSequence`: the morning's walk-in and stretch come first).
public func mayPostDailyLetter(_ state: AnoState, night: Bool, writing: Bool, inRoomSequence: Bool) -> Bool {
    !inRoomSequence && mayStartFramePlan(state, night: night, writing: writing) && state.deferred.isEmpty
}
