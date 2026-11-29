/// At night she rests chin on hand at the desk, in the night light, this long before she
/// touches the lamp, it goes out, and she leaves.
public let nightHoldMillis: Int64 = 5_000

/// In the morning the empty day room shows this long before she walks in.
public let morningEmptyMillis: Int64 = 1_500

/// The night waits for a motion that must play to its end (Nihi's visit) at most this long (owner, 2026-11-28).
public let nightBusyWaitMillis: Int64 = 60_000

/// Mid-motion (walking, carrying the frame, posting), the night's cut waits at most this long
/// for her to come to rest, so it never jumps out of the middle of a clip and, from the day
/// rest, only the light changes (2026-11-29; Android has it too).
public let nightSettleWaitMillis: Int64 = 15_000

/// True when the night may cut without jumping out of a motion: she rests (also on a cut's
/// first frame) with no plan and nothing asked for that she has not reached.
public func isAtRestForNight(_ state: AnoState) -> Bool {
    state.resting && state.plan.isEmpty && !state.isPending
}

/// What the room shows turns at the latest this long after the night's or the morning's cut,
/// should the room's video never report its first frame (no video, a failed player).
public let cutShownTimeoutMillis: Int64 = 1_000

public enum RoomPhase: Sendable {
    case day
    case night
}

/// Which of the director's cuts (`AnoState.cutId`) the room's video shows (port of Android's
/// `ShownCut`). The player reports a cut once it has drawn its first frame, a moment after
/// the director made it. `RoomNight` waits for it, so the theme, and the wall above the
/// video with it, change on the same frame as the picture. Main thread.
public final class ShownCut {
    public let id = RoomSignal(0)

    public init() {}

    /// The player has drawn the first frame of the director's cut `cutId`.
    public func shown(_ cutId: Int) {
        id.set(cutId)
    }
}

/// Night and morning in Ano's room (port of Android's `RoomNight`; docs/ano-behavior.md).
/// Both are an instant cut, no fade (owner, 2026-11-28):
/// - night: the room cuts to her chin on hand at the desk in the night light, the lamp on
///   (`nightClip`'s first frame: from the day rest only the light changes); after
///   `holdMillis` she touches the lamp, it goes out, and she leaves; the room rests empty
///   and dark.
/// - morning: the room cuts to the empty day room (`morningClip`'s first frame); after
///   `emptyMillis` she walks in, sits and stretches. Without that clip, the room cuts
///   straight to her at the desk, and she stretches.
///
/// `phase` turns at once when `night()` or `morning()` is called: the scheduling rules read
/// it. `shownPhase` is what the room shows: it turns once the cut is on screen (`shownCut`
/// reaches it on the new clip's first frame), or after `cutShownTimeoutMillis` at the
/// latest. Her rest at the night desk, and the empty morning room, count from then.
///
/// The night does not cut into a motion that must play to its end (Nihi's visit): while
/// `busy` is true for the director's state, the cut waits (the phase is night at once), but
/// at most `busyWaitMillis`; then it cuts anyway. After that, while she is not `settled` (in
/// the middle of a motion; `isAtRestForNight`), the cut waits at most `settleWaitMillis` more.
/// The default never waits for that; the kiosk passes `isAtRestForNight` (on Android too).
///
/// `follow` reacts to changes of the night signal only, so `night()` and `morning()` can
/// also be called directly (debug) without the signal undoing them. A new sequence cancels
/// one still running. Main thread.
public final class RoomNight {
    public let phase = RoomSignal(RoomPhase.day)
    public let shownPhase = RoomSignal(RoomPhase.day)
    /// True while a night or morning sequence is under way (from the call until her last
    /// request of it): the night waiting to cut, the cut's hold, the empty morning room.
    public let sequenceActive = RoomSignal(false)

    /// `sequenceActive`'s value (Android's `inSequence`).
    public var inSequence: Bool { sequenceActive.value }

    private let director: AnoDirector
    private let scheduler: RoomScheduler
    private let shownCut: RoomSignal<Int>
    private let holdMillis: Int64
    private let emptyMillis: Int64
    private let busy: (AnoState) -> Bool
    private let busyWaitMillis: Int64
    private let cutShownTimeout: Int64
    private let settled: (AnoState) -> Bool
    private let settleWaitMillis: Int64
    private var sequence = RoomCancelBag()
    private var lastSignal: Bool?

    public init(
        director: AnoDirector,
        scheduler: RoomScheduler,
        shownCut: RoomSignal<Int>,
        holdMillis: Int64 = nightHoldMillis,
        emptyMillis: Int64 = morningEmptyMillis,
        busy: @escaping (AnoState) -> Bool = { _ in false },
        busyWaitMillis: Int64 = nightBusyWaitMillis,
        cutShownTimeout: Int64 = cutShownTimeoutMillis,
        settled: @escaping (AnoState) -> Bool = { _ in true },
        settleWaitMillis: Int64 = nightSettleWaitMillis
    ) {
        self.director = director
        self.scheduler = scheduler
        self.shownCut = shownCut
        self.holdMillis = holdMillis
        self.emptyMillis = emptyMillis
        self.busy = busy
        self.busyWaitMillis = busyWaitMillis
        self.cutShownTimeout = cutShownTimeout
        self.settled = settled
        self.settleWaitMillis = settleWaitMillis
    }

    /// Good night: once she is not busy (or `busyWaitMillis` has passed) and then settled (or
    /// `settleWaitMillis` has passed), cut to her at the night desk; she then touches the lamp
    /// and leaves, and the room stays dark.
    public func night() {
        phase.set(.night)
        guard let clip = director.graph.clip(named: nightClip.name) else { return showWithoutCut(.night) }
        let job = newSequence()
        job.add(RoomWait.until(
            { [director, busy] in !busy(director.value) },
            watching: [director.state],
            timeoutMillis: busyWaitMillis,
            scheduler: scheduler
        ) { [weak self, weak job] _ in
            guard let self, let job else { return }
            job.add(RoomWait.until(
                { [director, settled] in settled(director.value) },
                watching: [director.state],
                timeoutMillis: self.settleWaitMillis,
                scheduler: self.scheduler
            ) { [weak self, weak job] _ in
                guard let self, let job else { return }
                self.cutToNight(clip, in: job)
            })
        })
    }

    /// The night's cut, then (once on screen) her rest at the night desk before she leaves.
    private func cutToNight(_ clip: AnoClip, in job: RoomCancelBag) {
        cut(to: clip, showing: .night, in: job) { [weak self, weak job] in
            guard let self, let job else { return }
            job.add(self.scheduler.after(self.holdMillis) { [weak self] in
                guard let self else { return }
                if self.director.value.target == clip.from { self.director.request(clip.to) }
                self.sequenceActive.set(false)
            })
        }
    }

    /// Good morning: cut to the empty day room, then she walks in and stretches.
    public func morning() {
        phase.set(.day)
        guard let clip = director.graph.clip(named: morningClip.name) ?? director.graph.hold(of: .idle) else {
            return showWithoutCut(.day)
        }
        let job = newSequence()
        cut(to: clip, showing: .day, in: job) { [weak self, weak job] in
            guard let self, let job else { return }
            job.add(self.scheduler.after(self.emptyMillis) { [weak self] in
                guard let self else { return }
                if self.director.value.target == clip.from { self.director.request(.stretch) }
                self.sequenceActive.set(false)
            })
        }
    }

    /// The night signal (true while the room is dark) changed: true starts the night, false
    /// after a night brings the morning. Only changes count (a start in a dark room is one).
    public func nightSignal(_ isNight: Bool) {
        guard isNight != lastSignal else { return }
        lastSignal = isNight
        if isNight {
            night()
        } else if phase.value == .night {
            morning()
        }
    }

    /// Stops any sequence under way (the room goes away).
    public func cancel() {
        sequence.cancel()
        sequenceActive.set(false)
    }

    // MARK: - Private

    /// The room cuts to `clip` (no fade) and shows `shown` once the cut is on screen.
    private func cut(to clip: AnoClip, showing shown: RoomPhase, in job: RoomCancelBag, then: @escaping () -> Void) {
        director.cut(clip)
        let cutId = director.value.cutId
        job.add(RoomWait.until(
            { [shownCut] in shownCut.value >= cutId },
            watching: [shownCut],
            timeoutMillis: cutShownTimeout,
            scheduler: scheduler
        ) { [weak self] _ in
            self?.shownPhase.set(shown)
            then()
        })
    }

    /// Without the clip to cut to: no sequence, the room shows `shown` at once.
    private func showWithoutCut(_ shown: RoomPhase) {
        sequence.cancel()
        sequenceActive.set(false)
        shownPhase.set(shown)
    }

    private func newSequence() -> RoomCancelBag {
        sequence.cancel()
        let job = RoomCancelBag()
        sequence = job
        sequenceActive.set(true)
        return job
    }
}
