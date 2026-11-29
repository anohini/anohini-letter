/// What Ano is doing: the clip on screen, the clip queued after it, the pose she is heading
/// for, and whether she is resting (port of Android's `AnoState`).
///
/// While `resting`, the player has stopped on the last frame of `playing` (the keyframe of
/// the pose she rests in), or on its first frame when `restingAtStart` (after a cut), and
/// `next` is nil. While a clip plays, a nil `next` means she rests when it ends. `plan`
/// holds the clips still to play of a planned chain; `cutId` changes on every cut, so the
/// player knows to replace what it plays instead of queueing. `deferred` holds requests she
/// cannot reach from where she is (carrying the frame), in order, until she can.
public struct AnoState: Equatable, Sendable {
    public var playing: AnoClip
    public var next: AnoClip?
    public var target: AnoPose
    public var resting: Bool
    public var restingAtStart: Bool
    public var plan: [AnoClip]
    public var cutId: Int
    public var deferred: [AnoPose]

    public init(
        playing: AnoClip,
        next: AnoClip?,
        target: AnoPose,
        resting: Bool,
        restingAtStart: Bool = false,
        plan: [AnoClip] = [],
        cutId: Int = 0,
        deferred: [AnoPose] = []
    ) {
        self.playing = playing
        self.next = next
        self.target = target
        self.resting = resting
        self.restingAtStart = restingAtStart
        self.plan = plan
        self.cutId = cutId
        self.deferred = deferred
    }

    /// The pose she is in: where she rests, or where the playing clip starts.
    public var current: AnoPose { resting && !restingAtStart ? playing.to : playing.from }

    /// True until she rests in (or holds) `target`; a one-shot target is always pending.
    public var isPending: Bool { !(current == target && plan.isEmpty && (resting || playing.isHold)) }

    /// The pose the next clip starts from: where she rests, or where the playing clip ends.
    var nextFrom: AnoPose { resting ? current : playing.to }

    /// A short description for the log.
    public var summary: String {
        let how = restingAtStart ? "resting on its first frame" : (resting ? "resting" : "playing")
        return "\(playing.name) \(how), next \(next?.name ?? "-"), plan \(plan.map(\.name)), cut \(cutId)"
    }
}
