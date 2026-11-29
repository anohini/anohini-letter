/// At most this many requests wait while she carries the frame (menu taps beyond are dropped).
private let maxDeferred = 4

/// Ano's clip state machine (pure; port of Android's `AnoDirector`). Most of the time she
/// rests, still, on a pose; a rest timer outside the director (`RestTimer`) now and then
/// plays the pose's hold clip once. The player reports each clip it starts and the end of
/// the last one; the menu and the app request poses.
///
/// A request while she rests starts at once (resting is a clip boundary). A request while a
/// clip plays only changes the queued clip, never the one playing. The latest request wins
/// (no queue). A holdable pose is a place to rest; a one-shot pose plays once and then she
/// returns to idle and rests there. A plan is a request for an exact chain of clips; a
/// `cut` jumps to another clip at once.
///
/// A request for a pose she cannot reach from where she is now (while she carries the
/// frame) but can from the desk is deferred, never lost: deferred requests apply in order
/// at the clip boundaries, the first once no plan remains, each next one once she has
/// reached the one before. A request she could not reach even from the desk is ignored. A
/// cut drops deferred requests.
///
/// Routes use the clips without the frame, and the clips with the frame hung while
/// `frameHung` is true; clips that carry the frame are used by plans only.
///
/// Not thread-safe: call it from one thread (the main thread).
public final class AnoDirector {
    public let graph: ClipGraph
    private let frameHung: () -> Bool
    private let idleHold: AnoClip

    /// The director's state; observers hear of every change.
    public let state: RoomSignal<AnoState>

    /// Starts resting at idle (on the first frame of the idle hold, the idle keyframe).
    public init(graph: ClipGraph = anoClipGraph, frameHung: @escaping () -> Bool = { false }) {
        guard let idleHold = graph.hold(of: .idle) else { preconditionFailure("The graph needs an idle hold") }
        self.graph = graph
        self.frameHung = frameHung
        self.idleHold = idleHold
        self.state = RoomSignal(AnoState(playing: idleHold, next: nil, target: .idle, resting: true))
    }

    public var value: AnoState { state.value }

    /// The menu poses she can reach from where she is now (idle always).
    public func reachablePoses() -> [AnoPose] {
        let from = value.nextFrom
        return AnoPose.allCases.filter { pose in
            pose.inMenu && (pose == .idle || pose == from || !graph.route(from: from, to: pose, usable: usable).isEmpty)
        }
    }

    /// Asks Ano to go to `pose`. Replaces any earlier request or plan; a no-op when it is
    /// already the target. Deferred while she cannot reach it from where she is but can from
    /// the desk; ignored when she could not reach it at all. A pose that is a motion (posting
    /// the letter) plays its clips like a plan.
    public func request(_ pose: AnoPose) {
        let now = value
        if pose == now.target && now.plan.isEmpty { return }
        if !canReach(from: now.nextFrom, pose) {
            if canReach(from: .idle, pose) && now.deferred.last != pose && now.deferred.count < maxDeferred {
                var deferred = now
                deferred.deferred = now.deferred + [pose]
                state.set(deferred)
            }
            return
        }
        state.set(requested(now, pose))
    }

    /// Asks Ano to play exactly `clips`, in order (each must start where the one before
    /// ends), after reaching the first one's start by the shortest route. Afterwards she
    /// rests at the last clip's end if that pose is holdable, else returns to idle. Replaces
    /// any earlier request or plan.
    public func requestPlan(_ clips: [AnoClip]) {
        precondition(!clips.isEmpty, "A plan needs at least one clip")
        precondition(zip(clips, clips.dropFirst()).allSatisfy { $0.to == $1.from }, "Plan clips must chain")
        state.set(planned(value, clips))
    }

    /// Jumps to `clip` at once, paused on its first frame: she rests there (in `clip.from`)
    /// until the next request. Drops any queued clip, plan and deferred request. The picture
    /// changes without a transition (night and morning, `RoomNight`).
    public func cut(_ clip: AnoClip) {
        state.set(AnoState(
            playing: clip,
            next: nil,
            target: clip.from,
            resting: true,
            restingAtStart: true,
            cutId: value.cutId + 1
        ))
    }

    /// The player started `started` (normally the queued clip).
    public func advance(_ started: AnoClip) {
        let now = value
        state.set(withDeferred(self.started(started, target: now.target, plan: now.plan, cutId: now.cutId, deferred: now.deferred)))
    }

    /// The playing clip ended with nothing queued: she rests on its last frame.
    public func clipEnded() {
        let now = value
        if now.resting { return }
        if let next = now.next {
            state.set(withDeferred(started(next, target: now.target, plan: now.plan, cutId: now.cutId, deferred: now.deferred)))
        } else {
            var rested = now
            rested.resting = true
            rested.restingAtStart = false
            state.set(withDeferred(rested))
        }
    }

    /// Time to move a little: while resting, play the pose's hold clip once.
    public func restTimerFired() {
        let now = value
        guard now.resting, let hold = graph.hold(of: now.current) else { return }
        state.set(started(hold, target: now.target, plan: now.plan, cutId: now.cutId, deferred: now.deferred))
    }

    // MARK: - Private

    private func requested(_ now: AnoState, _ pose: AnoPose) -> AnoState {
        if let motion = graph.motion(of: pose) { return planned(now, motion) }
        let toward = decide(from: now.nextFrom, target: pose, plan: [])
        if !now.resting {
            var queued = now
            queued.target = pose
            queued.next = toward
            queued.plan = []
            return queued
        }
        if let toward { return started(toward, target: pose, plan: [], cutId: now.cutId, deferred: now.deferred) }
        var resting = now
        resting.target = pose
        resting.plan = []
        return resting
    }

    /// True if she can get to `pose` from `from`; for a motion, to where its first clip starts.
    private func canReach(from: AnoPose, _ pose: AnoPose) -> Bool {
        let entry = graph.motion(of: pose)?.first?.from ?? pose
        return entry == from || !graph.route(from: from, to: entry, usable: usable).isEmpty
    }

    /// Applies the first deferred request if its time has come (see the type's doc).
    private func withDeferred(_ state: AnoState) -> AnoState {
        guard let head = state.deferred.first else { return state }
        if !state.plan.isEmpty { return state }
        if state.target != .idle && state.isPending { return state }
        if !canReach(from: state.nextFrom, head) { return state }
        var rest = state
        rest.deferred = Array(state.deferred.dropFirst())
        return head == rest.target ? rest : requested(rest, head)
    }

    private func planned(_ now: AnoState, _ clips: [AnoClip]) -> AnoState {
        let target = clips[clips.count - 1].to
        let toward = decide(from: now.nextFrom, target: target, plan: clips)
        if !now.resting {
            var queued = now
            queued.target = target
            queued.next = toward
            queued.plan = clips
            return queued
        }
        if let toward { return started(toward, target: target, plan: clips, cutId: now.cutId, deferred: now.deferred) }
        var resting = now
        resting.target = target
        resting.plan = clips
        return resting
    }

    /// `clip` starts. Leaving a reached one-shot pose turns the target back to idle.
    private func started(_ clip: AnoClip, target: AnoPose, plan: [AnoClip], cutId: Int, deferred: [AnoPose]) -> AnoState {
        let remaining = plan.first == clip ? Array(plan.dropFirst()) : plan
        let newTarget = remaining.isEmpty && clip.from == target && !target.holdable ? AnoPose.idle : target
        return AnoState(
            playing: clip,
            next: decide(from: clip.to, target: newTarget, plan: remaining),
            target: newTarget,
            resting: false,
            plan: remaining,
            cutId: cutId,
            deferred: deferred
        )
    }

    /// The clip after one that ends on `from`; nil means rest there.
    private func decide(from: AnoPose, target: AnoPose, plan: [AnoClip]) -> AnoClip? {
        if let planned = plan.first {
            return planned.from == from ? planned : graph.route(from: from, to: planned.from, usable: usable).first
        }
        if from != target {
            return graph.route(from: from, to: target, usable: usable).first
                ?? graph.route(from: from, to: .idle, usable: usable).first
        }
        if target.holdable { return nil }
        return graph.route(from: from, to: .idle, usable: usable).first
    }

    private func usable(_ clip: AnoClip) -> Bool {
        switch clip.frameUse {
        case .none: true
        case .hung: frameHung()
        case .carry: false
        }
    }
}
