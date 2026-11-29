/// What one video frame of the room shows (port of Android's `RoomFrameRef`): frame `index`
/// of `clip` (the `position`-th clip of its sequence); the photo composited onto the frame
/// where it moves in the video (`compositePhoto`), or hung as the static overlay over a
/// clip without the frame (`overlayPhoto`); and whether it is a night clip. Photos are ids.
public struct RoomFrameRef: Equatable, Sendable {
    public let clip: AnoClip
    public let index: Int
    public let position: Int
    public let compositePhoto: String?
    public let overlayPhoto: String?
    public let night: Bool
}

/// The clips the player plays back to back since it last started (port of Android's
/// `RoomSequence`, looked up by clip position and frame index: the frame pump knows both,
/// so the ExoPlayer timeline is gone). `clips` start with the wall frame in `frameAtStart`;
/// `incoming` is the photo of a frame she carries in; `withdrawn` photos (deleted by the
/// family) are never drawn. Pure and immutable.
public struct RoomSequence: Equatable, Sendable {
    public var clips: [AnoClip]
    public var frameAtStart: WallFrame
    public var incoming: String?
    public var wallClips: WallFrameClips?
    public var withdrawn: Set<String>

    public init(
        clips: [AnoClip] = [],
        frameAtStart: WallFrame = WallFrame(),
        incoming: String? = nil,
        wallClips: WallFrameClips? = nil,
        withdrawn: Set<String> = []
    ) {
        self.clips = clips
        self.frameAtStart = frameAtStart
        self.incoming = incoming
        self.wallClips = wallClips
        self.withdrawn = withdrawn
    }

    /// Frame `index` of the `position`-th clip (an index past its end is its last frame);
    /// nil outside the sequence.
    public func at(position: Int, index: Int) -> RoomFrameRef? {
        guard clips.indices.contains(position), index >= 0 else { return nil }
        let clip = clips[position]
        let frame = min(index, clip.frameCount - 1)
        let before = frameBefore(position)
        let night = clip.from.isNight || clip.to.isNight
        let hung = before.hung.flatMap { withdrawn.contains($0) ? nil : $0 }
        switch clip.frameUse {
        case .none:
            return RoomFrameRef(clip: clip, index: frame, position: position, compositePhoto: nil, overlayPhoto: hung, night: night)
        case .hung:
            return RoomFrameRef(clip: clip, index: frame, position: position, compositePhoto: hung, overlayPhoto: nil, night: night)
        case .carry:
            let inHands = wallClips.map { before.onClipStarted(clip, $0, incoming: incoming) }
            let photo = (inHands?.carried ?? inHands?.hung).flatMap { withdrawn.contains($0) ? nil : $0 }
            return RoomFrameRef(clip: clip, index: frame, position: position, compositePhoto: photo, overlayPhoto: nil, night: night)
        }
    }

    /// The same sequence with `photo` no longer drawn anywhere.
    public func withoutPhoto(_ photo: String) -> RoomSequence {
        var copy = self
        copy.withdrawn.insert(photo)
        return copy
    }

    /// The wall frame at the start of the `position`-th clip.
    public func frameBefore(_ position: Int) -> WallFrame {
        guard let wallClips else { return frameAtStart }
        return clips.prefix(position).reduce(frameAtStart) { frame, clip in frame.after(clip, wallClips, incoming: incoming) }
    }

    /// The same sequence with its clips from `keep` on replaced by `next` (or dropped).
    public func withNext(keep: Int, _ next: AnoClip?) -> RoomSequence {
        var copy = self
        copy.clips = Array(clips.prefix(keep)) + (next.map { [$0] } ?? [])
        return copy
    }

    /// The same sequence without its first `count` clips (played); their frame state carries over.
    public func dropPlayed(_ count: Int) -> RoomSequence {
        guard count > 0 else { return self }
        var copy = self
        copy.frameAtStart = frameBefore(count)
        copy.clips = Array(clips.dropFirst(count))
        return copy
    }
}
