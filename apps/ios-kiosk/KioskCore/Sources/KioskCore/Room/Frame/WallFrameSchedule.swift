/// Swaps of the wall photo are this far apart: a random interval from 5 to 10 minutes.
public let frameSwapMinMillis: Int64 = 5 * 60_000
public let frameSwapMaxMillis: Int64 = 10 * 60_000

/// A plan that could not start (its photo did not decode, or she got busy) is tried again after this long.
public let framePlanRetryMillis: Int64 = 10_000

public func frameSwapIntervalMillis<R: RandomNumberGenerator>(using random: inout R) -> Int64 {
    Int64.random(in: frameSwapMinMillis...frameSwapMaxMillis, using: &random)
}

public func frameSwapIntervalMillis() -> Int64 {
    var random = SystemRandomNumberGenerator()
    return frameSwapIntervalMillis(using: &random)
}

/// A chain of clips for the director (`AnoDirector.requestPlan`) and the photo she carries in, if any.
public struct FramePlan: Equatable, Sendable {
    public let clips: [AnoClip]
    public let incoming: String?

    public init(clips: [AnoClip], incoming: String?) {
        self.clips = clips
        self.incoming = incoming
    }
}

/// What to do with the wall frame given the family's photos (`photoIds`, newest first):
/// - nothing on the wall, photos: carry the newest in and hang it;
/// - a photo on the wall and another to show (or the hung one was removed): take it down,
///   carry it out, carry the next one in, hang it;
/// - a photo on the wall and no photos any more: take it down and carry it out (only with
///   a clip back from away without a frame, `WallFrameClips.fromAway`);
/// - otherwise (one photo, already hung; or no photos and no frame): nil.
public func nextFramePlan(_ frame: WallFrame, photoIds: [String], clips: WallFrameClips) -> FramePlan? {
    guard let hung = frame.hung else {
        guard let newest = photoIds.first else { return nil }
        return FramePlan(clips: [clips.toAway, clips.carryIn, clips.hang], incoming: newest)
    }
    if photoIds.isEmpty {
        return clips.fromAway.map { FramePlan(clips: [clips.takeDown, clips.carryOut, $0], incoming: nil) }
    }
    if photoIds.count > 1 || !photoIds.contains(hung) {
        return FramePlan(clips: [clips.takeDown, clips.carryOut, clips.carryIn, clips.hang], incoming: nextPhotoId(photoIds, after: hung))
    }
    return nil
}

/// A frame change is ambient: it starts only by day, while she rests at her desk with
/// nothing else asked for, and never while a note is being written (`writing`).
public func mayStartFramePlan(_ state: AnoState, night: Bool, writing: Bool) -> Bool {
    !night && !writing && state.resting && state.current == .idle && state.target == .idle && state.plan.isEmpty
}

/// Runs the wall frame until cancelled (port of Android's `runWallFrameSchedule`): the first
/// plan as soon as one is due and allowed once `initialWaitMillis` has passed (0: at once,
/// the first hang after start; after a photo was restored on the wall, a swap interval),
/// then each next one at least `nextInterval` after the one before started. `allowed` says
/// whether a plan may start in a director state; `start` carries it out and says (maybe
/// later) whether it did; if not, it is tried again after `framePlanRetryMillis`. The
/// plan is looked at again whenever one of `watching` changes.
public final class WallFrameSchedule {
    private let director: AnoDirector
    private let photoIds: () -> [String]
    private let frame: RoomSignal<WallFrame>
    private let watching: [RoomObservable]
    private let clips: WallFrameClips
    private let allowed: (AnoState) -> Bool
    private let start: (FramePlan, @escaping (Bool) -> Void) -> Void
    private let nextInterval: () -> Int64
    private let scheduler: RoomScheduler
    private var pending: RoomCancellable?
    private var cancelled = false

    public init(
        director: AnoDirector,
        photoIds: @escaping () -> [String],
        frame: RoomSignal<WallFrame>,
        watching: [RoomObservable],
        clips: WallFrameClips,
        allowed: @escaping (AnoState) -> Bool,
        start: @escaping (FramePlan, @escaping (Bool) -> Void) -> Void,
        nextInterval: @escaping () -> Int64 = { frameSwapIntervalMillis() },
        scheduler: RoomScheduler
    ) {
        self.director = director
        self.photoIds = photoIds
        self.frame = frame
        self.watching = watching
        self.clips = clips
        self.allowed = allowed
        self.start = start
        self.nextInterval = nextInterval
        self.scheduler = scheduler
    }

    public func run(initialWaitMillis: Int64 = 0) {
        cycle(after: initialWaitMillis)
    }

    public func cancel() {
        cancelled = true
        pending?.cancel()
        pending = nil
    }

    private func cycle(after waitMillis: Int64) {
        guard !cancelled else { return }
        if waitMillis > 0 {
            pending = scheduler.after(waitMillis) { [weak self] in self?.awaitPlan() }
        } else {
            awaitPlan()
        }
    }

    private func duePlan() -> FramePlan? {
        allowed(director.value) ? nextFramePlan(frame.value, photoIds: photoIds(), clips: clips) : nil
    }

    private func awaitPlan() {
        guard !cancelled else { return }
        let wait = RoomWait.until({ [weak self] in self?.duePlan() != nil }, watching: [director.state, frame] + watching) { [weak self] _ in
            guard let self, !self.cancelled, let plan = self.duePlan() else { return }
            self.start(plan) { [weak self] started in
                guard let self else { return }
                self.cycle(after: started ? self.nextInterval() : framePlanRetryMillis)
            }
        }
        // Done at once: what came after it is already pending.
        if !wait.isDone { pending = wait }
    }
}
