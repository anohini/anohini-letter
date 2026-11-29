/// A decoded wall picture, ready for the renderer (the app's type: a texture source).
/// KioskCore only needs to know it is there, and its size.
public protocol RoomPicture: AnyObject {
    var pixelWidth: Int { get }
    var pixelHeight: Int { get }
}

/// The room's shared state between the frame pump, the wall-frame schedule and the
/// renderer (port of Android's `RoomStage`; all on the main thread here):
/// - `wallFrame`: where the framed photo is now, advanced by the pump as clips start and
///   end (`clipStarted`, `clipFinished`, `cut`);
/// - `incoming`: the photo of the frame she carries in next (set when a plan starts);
/// - `sequence`: the clip the pump shows (and what may follow it), with the wall frame at
///   its start, which the renderer looks each video frame up in (`anchor`);
/// - `photos`: decoded pictures by id, for the renderer.
///
/// Without `wallClips` (the frame clips are not bundled) there is never a frame.
public final class RoomStage {
    public let wallClips: WallFrameClips?
    public let wallFrame = RoomSignal(WallFrame())

    /// The wall frame just before the clip that started last (for re-anchoring on that clip).
    public private(set) var frameAtClipStart = WallFrame()

    public var incoming: String?

    /// The clips the pump shows since it last anchored; a new `anchorId` per anchor.
    public private(set) var sequence: RoomSequence
    public private(set) var anchorId = 0

    public var photos: [String: RoomPicture] = [:]

    public init(wallClips: WallFrameClips?) {
        self.wallClips = wallClips
        self.sequence = RoomSequence(wallClips: wallClips)
    }

    public var frameHung: Bool { wallFrame.value.hung != nil }

    /// The pump starts anew: `clips`, the first starting with `frame`.
    public func anchor(_ clips: [AnoClip], frame: WallFrame) {
        anchorId += 1
        sequence = RoomSequence(clips: clips, frameAtStart: frame, incoming: incoming, wallClips: wallClips)
    }

    /// Changes the published sequence (same anchor).
    public func updateSequence(_ change: (RoomSequence) -> RoomSequence) {
        var changed = change(sequence)
        changed.incoming = incoming
        sequence = changed
    }

    public func clipStarted(_ clip: AnoClip) {
        frameAtClipStart = wallFrame.value
        guard let wallClips else { return }
        wallFrame.set(wallFrame.value.onClipStarted(clip, wallClips, incoming: incoming))
    }

    public func clipFinished(_ clip: AnoClip) {
        guard let wallClips else { return }
        wallFrame.set(wallFrame.value.onClipFinished(clip, wallClips))
    }

    public func cut() {
        wallFrame.set(wallFrame.value.onCut())
    }

    /// `photo` goes on the wall now, as if it had hung there all along (restored after a
    /// restart): hung, and drawn from the next video frame on, over the clip playing and
    /// those after it. Its decoded picture must already be in `photos`. Only on an empty
    /// wall. Call while the frame is not in the video (behind a fade).
    public func restoreHung(_ photo: String) {
        guard wallFrame.value == WallFrame() else { return }
        frameAtClipStart.hung = photo
        updateSequence { sequence in
            var restored = sequence
            restored.frameAtStart.hung = photo
            restored.withdrawn.remove(photo)
            return restored
        }
        wallFrame.set(WallFrame(hung: photo))
    }

    /// The hung photo comes off the wall now (it was withdrawn): no longer drawn from the
    /// next video frame on, and no longer kept decoded. Call while the frame is not in the
    /// video (behind a fade).
    public func takeDownHung() {
        guard let hung = wallFrame.value.hung else { return }
        updateSequence { $0.withoutPhoto(hung) }
        photos[hung] = nil
        // A pump started anew on the clip playing must not bring it back.
        if frameAtClipStart.hung == hung { frameAtClipStart.hung = nil }
        var frame = wallFrame.value
        frame.hung = nil
        wallFrame.set(frame)
    }
}
