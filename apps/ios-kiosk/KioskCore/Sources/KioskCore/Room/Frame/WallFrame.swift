/// Where the framed photo is: `hung` on the wall (photo id), or `carried` by Ano (photo id),
/// or neither (port of Android's `WallFrame`). Not both: taking it down moves the photo
/// from the wall to her hands.
public struct WallFrame: Equatable, Sendable {
    public var hung: String?
    public var carried: String?

    public init(hung: String? = nil, carried: String? = nil) {
        self.hung = hung
        self.carried = carried
    }

    /// `clip` starts; `incoming` is the photo in the frame she carries in.
    public func onClipStarted(_ clip: AnoClip, _ clips: WallFrameClips, incoming: String?) -> WallFrame {
        switch clip {
        case clips.takeDown: WallFrame(hung: nil, carried: hung)
        case clips.carryIn: WallFrame(hung: hung, carried: incoming)
        default: self
        }
    }

    /// `clip` played to its end.
    public func onClipFinished(_ clip: AnoClip, _ clips: WallFrameClips) -> WallFrame {
        switch clip {
        case clips.hang: WallFrame(hung: carried, carried: nil)
        case clips.carryOut: WallFrame(hung: hung, carried: nil)
        default: self
        }
    }

    /// `clip` played from start to end.
    public func after(_ clip: AnoClip, _ clips: WallFrameClips, incoming: String?) -> WallFrame {
        onClipStarted(clip, clips, incoming: incoming).onClipFinished(clip, clips)
    }

    /// A cut (night or morning) takes the room elsewhere: a frame in her hands is gone, a hung one stays.
    public func onCut() -> WallFrame {
        WallFrame(hung: hung, carried: nil)
    }
}

/// The clips of the framed family photo on the wall (port of Android's `WallFrameClips`):
/// - `takeDown`: from the desk she takes hold of the frame on the wall (r19 -> r18c).
/// - `carryOut`: she lifts it off and carries it out (r18c -> r09b).
/// - `carryIn`: she carries a frame in and holds it up at the wall (r09b -> r18c).
/// - `hang`: she lets go and goes back to the desk (r18c -> r19); the frame stays.
/// - `toAway`: she walks out without a frame, the chair pushed left (D -> r09b).
/// - `fromAway`: she walks back in without a frame (r09b -> D), if such a clip exists;
///   without it, a hung frame is never taken away for good.
public struct WallFrameClips: Equatable, Sendable {
    public let takeDown: AnoClip
    public let carryOut: AnoClip
    public let carryIn: AnoClip
    public let hang: AnoClip
    public let toAway: AnoClip
    public let fromAway: AnoClip?

    /// Nil when the clips do not fit together (see the type's doc).
    public init?(takeDown: AnoClip, carryOut: AnoClip, carryIn: AnoClip, hang: AnoClip, toAway: AnoClip, fromAway: AnoClip? = nil) {
        let desk = hang.to
        let wall = hang.from
        let away = carryOut.to
        guard takeDown.from == desk, takeDown.to == wall,
              carryOut.from == wall,
              carryIn.from == away, carryIn.to == wall,
              toAway.from == desk, toAway.to == away,
              fromAway.map({ $0.from == away && $0.to == desk }) ?? true
        else { return nil }
        self.takeDown = takeDown
        self.carryOut = carryOut
        self.carryIn = carryIn
        self.hang = hang
        self.toAway = toAway
        self.fromAway = fromAway
    }

    /// The motion-2 frame clips in `graph`, or nil while any of them is missing.
    public static func motion2(_ graph: ClipGraph) -> WallFrameClips? {
        guard let takeDown = graph.clip(named: "ano_r19_to_r18c"),
              let carryOut = graph.clip(named: "ano_r18c_to_r09b"),
              let carryIn = graph.clip(named: "ano_r09b_to_r18c"),
              let hang = graph.clip(named: "ano_r18c_to_r19"),
              let toAway = graph.clip(named: "ano_d_to_r09b")
        else { return nil }
        return WallFrameClips(
            takeDown: takeDown, carryOut: carryOut, carryIn: carryIn, hang: hang, toAway: toAway,
            fromAway: graph.clip(named: "ano_r09b_to_d")
        )
    }
}
