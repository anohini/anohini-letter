/// Ano's clips are 24 fps.
public let clipFrameRate: Double = 24

/// Frames in most of Ano's clips (5 s at 24 fps, plus the closing keyframe); a 10 s clip has 241.
public let clipFrameCount = 121

/// How the wall frame appears in a clip.
public enum FrameUse: Sendable {
    /// No frame in the video: the app draws the hung frame over it (if a photo is hung).
    case none
    /// The frame hangs in the video (the clip starts from r19): only with a photo hung.
    case hung
    /// The frame is carried, hung or taken down in the video: only inside a planned chain.
    case carry
}

/// One video clip: it starts on the `from` keyframe and ends on the `to` keyframe. A clip
/// with `from == to` is a hold loop. `name` is the clip's file name without `.mp4`;
/// `frameCount` its frames at 24 fps (121 for 5 s). A `planOnly` clip is never on a route:
/// it plays only when asked for by name (a plan, or the motion of a pose).
public struct AnoClip: Hashable, Sendable, CustomStringConvertible {
    public let from: AnoPose
    public let to: AnoPose
    public let name: String
    public let frameUse: FrameUse
    public let frameCount: Int
    public let planOnly: Bool

    public init(
        from: AnoPose,
        to: AnoPose,
        name: String,
        frameUse: FrameUse = .none,
        frameCount: Int = clipFrameCount,
        planOnly: Bool = false
    ) {
        self.from = from
        self.to = to
        self.name = name
        self.frameUse = frameUse
        self.frameCount = frameCount
        self.planOnly = planOnly
    }

    public var isHold: Bool { from == to }

    public var description: String { name }
}

/// Poses are nodes and clips are edges; holds are self-loops (port of Android's
/// `ClipGraph`). Routes are the shortest chains of transition clips (breadth-first, in
/// declaration order) among the usable clips, so a new direct clip only needs a new entry
/// in the clip list.
///
/// A pose in `motions` is not a place but a motion: an exact chain of clips (by name) that
/// ends in another pose, e.g. posting the letter. Asking for it plays the chain.
public struct ClipGraph: Sendable {
    public let clips: [AnoClip]
    private let motions: [AnoPose: [String]]
    private let transitionsFrom: [AnoPose: [AnoClip]]

    public init(_ clips: [AnoClip], motions: [AnoPose: [String]] = [:]) {
        self.clips = clips
        self.motions = motions
        self.transitionsFrom = Dictionary(grouping: clips.filter { !$0.isHold }, by: \.from)
    }

    public func hold(of pose: AnoPose) -> AnoClip? {
        clips.first { $0.isHold && $0.from == pose }
    }

    public func clip(named name: String) -> AnoClip? {
        clips.first { $0.name == name }
    }

    /// The same graph with only the clips that are `available` (e.g. bundled).
    public func onlyAvailable(_ available: (String) -> Bool) -> ClipGraph {
        ClipGraph(clips.filter { available($0.name) }, motions: motions)
    }

    /// The clips `pose` stands for when it is a motion; nil for a plain pose, or while one of them is missing.
    public func motion(of pose: AnoPose) -> [AnoClip]? {
        guard let names = motions[pose] else { return nil }
        var chain: [AnoClip] = []
        for name in names {
            guard let clip = clip(named: name) else { return nil }
            chain.append(clip)
        }
        return chain.isEmpty ? nil : chain
    }

    /// The clips without the frame in the video: the default for routes.
    public static func withoutFrame(_ clip: AnoClip) -> Bool { clip.frameUse == .none }

    /// The transition clips from `from` to `to`; empty when they are the same pose or
    /// unreachable. By default only clips without the frame are used. `planOnly` clips are
    /// never used.
    public func route(from: AnoPose, to: AnoPose, usable: (AnoClip) -> Bool = ClipGraph.withoutFrame) -> [AnoClip] {
        if from == to { return [] }
        var arrivedBy: [AnoPose: AnoClip] = [:]
        var queue: [AnoPose] = [from]
        var head = 0
        while head < queue.count && arrivedBy[to] == nil {
            let pose = queue[head]
            head += 1
            // Filtered first, then recorded (as on Android: of two clips to one pose, the later wins).
            let leaving = (transitionsFrom[pose] ?? []).filter { clip in
                !clip.planOnly && usable(clip) && clip.to != from && arrivedBy[clip.to] == nil
            }
            for clip in leaving {
                arrivedBy[clip.to] = clip
                queue.append(clip.to)
            }
        }
        return path(to: to, arrivedBy: arrivedBy)
    }

    private func path(to: AnoPose, arrivedBy: [AnoPose: AnoClip]) -> [AnoClip] {
        var reversed: [AnoClip] = []
        var step = arrivedBy[to]
        while let clip = step {
            reversed.append(clip)
            step = arrivedBy[clip.from]
        }
        return reversed.reversed()
    }
}
