/// The clips of Nihi's visit, played as one plan in this order (`inOrder`, about 35 s;
/// port of Android's `NihiVisitClips`):
/// - `walkIn`: Nihi walks in from the bottom-left to the mailbox (D -> r21).
/// - `collect`: he takes the letter out, holds it up and stows it in his satchel (r21 -> r22).
///   The letters leave the mailbox when it starts.
/// - `leave`: he nods, closes the mailbox door and leaves to the left (r22 -> r23).
/// - `wave`: Ano gives a small wave and is back at her desk (r23 -> D).
public struct NihiVisitClips: Equatable, Sendable {
    public let walkIn: AnoClip
    public let collect: AnoClip
    public let leave: AnoClip
    public let wave: AnoClip

    /// Nil when the clips do not chain, or the visit does not end where it starts.
    public init?(walkIn: AnoClip, collect: AnoClip, leave: AnoClip, wave: AnoClip) {
        guard walkIn.to == collect.from, collect.to == leave.from, leave.to == wave.from, walkIn.from == wave.to else { return nil }
        self.walkIn = walkIn
        self.collect = collect
        self.leave = leave
        self.wave = wave
    }

    /// The four clips in play order, for `AnoDirector.requestPlan`.
    public var inOrder: [AnoClip] { [walkIn, collect, leave, wave] }

    /// True while `state` plays one of the visit's clips or still plans one; resting on the
    /// last frame of `wave` (back at her desk) is over, and so is anything after a cut.
    public func inProgress(_ state: AnoState) -> Bool {
        let clips = inOrder
        return (clips.contains(state.playing) && !state.resting) || state.plan.contains { clips.contains($0) }
    }

    /// The motion-2 visit clips in `graph`, or nil while any of them is missing (then Nihi never comes).
    public static func motion2(_ graph: ClipGraph) -> NihiVisitClips? {
        guard let walkIn = graph.clip(named: "ano_d_to_r21"),
              let collect = graph.clip(named: "ano_r21_to_r22"),
              let leave = graph.clip(named: "ano_r22_to_r23"),
              let wave = graph.clip(named: "ano_r23_to_d")
        else { return nil }
        return NihiVisitClips(walkIn: walkIn, collect: collect, leave: leave, wave: wave)
    }
}

/// Nihi, the postal cat, collects Ano's letters (port of Android's `NihiVisitRunner`; main
/// thread; docs/ano-behavior.md):
/// - each time she starts posting a letter (`postLetterClipName` starts playing) the
///   `mailbox` counts it; the first letter in the box makes Nihi due `nextDelay` later;
/// - once due, he comes at the first moment `allowed` lets him (`mayStartNihiVisit` with
///   the current night and writing state): the director plays his visit as one plan, and
///   every letter in the box goes with him;
/// - the box empties when he takes the letters out (`collect` starts). A visit cut short
///   before that leaves them, and he comes again at the next allowed moment.
///
/// The mailbox lives in memory only: a restart of the app forgets letters still waiting.
public final class NihiVisitRunner {
    public let mailbox = RoomSignal(NihiMailbox())

    private let director: AnoDirector
    private let clips: NihiVisitClips
    private let allowed: (AnoState) -> Bool
    private let scheduler: RoomScheduler
    private let nextDelay: () -> Int64
    private var subscription: RoomCancellable?
    private var pending: RoomCancellable?
    private var wasPosting = false
    private var wasCollecting = false
    private var cancelled = false

    public init(
        director: AnoDirector,
        clips: NihiVisitClips,
        allowed: @escaping (AnoState) -> Bool,
        scheduler: RoomScheduler,
        nextDelay: @escaping () -> Int64 = { nihiVisitDelayMillis() }
    ) {
        self.director = director
        self.clips = clips
        self.allowed = allowed
        self.scheduler = scheduler
        self.nextDelay = nextDelay
    }

    public func run() {
        guard subscription == nil, !cancelled else { return }
        subscription = director.state.observe(initial: true) { [weak self] state in self?.stateChanged(state) }
        awaitDue()
    }

    public func cancel() {
        cancelled = true
        subscription?.cancel()
        subscription = nil
        pending?.cancel()
        pending = nil
    }

    /// Debug: a letter waiting makes Nihi due now; he comes at the next allowed moment (at
    /// once if she is free). Returns false, doing nothing, when no letter is waiting.
    @discardableResult
    public func comeNow() -> Bool {
        guard !mailbox.value.isEmpty else { return false }
        mailbox.set(mailbox.value.dueBy(scheduler.nowMillis))
        return true
    }

    /// Counts a posting and empties the box at the collecting, each when its clip starts playing (not on the rest after it).
    private func stateChanged(_ state: AnoState) {
        let posting = state.playing.name == postLetterClipName && !state.resting
        if posting && !wasPosting {
            mailbox.set(mailbox.value.posted(nowMillis: scheduler.nowMillis, delayMillis: nextDelay()))
        }
        wasPosting = posting
        let collecting = state.playing == clips.collect && !state.resting
        if collecting && !wasCollecting { mailbox.set(mailbox.value.collected()) }
        wasCollecting = collecting
    }

    /// Waits until letters wait and their due time has come; a due time moved earlier counts at once.
    private func awaitDue() {
        guard !cancelled else { return }
        let mailbox = self.mailbox
        let scheduler = self.scheduler
        guard let due = mailbox.value.dueAtMillis else {
            return set(RoomWait.until({ mailbox.value.dueAtMillis != nil }, watching: [mailbox]) { [weak self] _ in self?.awaitDue() })
        }
        let wait = due - scheduler.nowMillis
        if wait <= 0 { return awaitFree() }
        set(RoomWait.until({ mailbox.value.dueAtMillis != due }, watching: [mailbox], timeoutMillis: wait, scheduler: scheduler) { [weak self] _ in
            self?.awaitDue()
        })
    }

    /// Once due: at the first moment she is free, the visit (if it is still due then).
    private func awaitFree() {
        guard !cancelled else { return }
        let director = self.director
        let allowed = self.allowed
        set(RoomWait.until({ allowed(director.value) }, watching: [director.state, mailbox]) { [weak self] _ in
            guard let self, !self.cancelled else { return }
            // Nothing happens between this check and the request: the wall frame may be waiting
            // for the same free moment, and whoever asks first gets it.
            guard self.mailbox.value.isDue(nowMillis: self.scheduler.nowMillis), self.allowed(self.director.value) else {
                return self.awaitDue()
            }
            self.director.requestPlan(self.clips.inOrder)
            self.awaitVisitOver()
        })
    }

    /// Once Nihi has taken the letters out, or his visit ended without it (cut short).
    private func awaitVisitOver() {
        let director = self.director
        let clips = self.clips
        let mailbox = self.mailbox
        set(RoomWait.until({ mailbox.value.isEmpty || !clips.inProgress(director.value) }, watching: [mailbox, director.state]) { [weak self] _ in
            self?.awaitDue()
        })
    }

    /// Keeps `wait` as the pending step, unless it is already over (a later step is pending then).
    private func set(_ wait: RoomWait) {
        if !wait.isDone { pending = wait }
    }
}
