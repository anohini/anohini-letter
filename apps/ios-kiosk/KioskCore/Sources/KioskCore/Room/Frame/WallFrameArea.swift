/// The hung frame's area in the clip (clip pixels): the static overlay's box (frame, mat and
/// shadow), the same as `WallFrameGeometry.box`. A tap there, while a photo hangs, shows that
/// photo large (port of Android's `WALL_FRAME_CLIP_AREA`).
public let wallFrameClipArea: PixelRect = PlateMapping.toClip(Motion2WallFrame.plateBox)

/// A rectangle in a container's units (points or pixels; right and bottom exclusive).
public struct ScreenRect: Equatable, Sendable {
    public let left: Double
    public let top: Double
    public let right: Double
    public let bottom: Double

    public init(left: Double, top: Double, right: Double, bottom: Double) {
        self.left = left
        self.top = top
        self.right = right
        self.bottom = bottom
    }

    public var width: Double { right - left }
    public var height: Double { bottom - top }

    public func contains(x: Double, y: Double) -> Bool {
        x >= left && x < right && y >= top && y < bottom
    }
}

/// `area` (clip pixels) where the clip is shown in `video` (container units, as from
/// `roomVideoFrame`); the clip is scaled evenly. Port of Android's `wallFrameArea`.
public func wallFrameArea(video: RoomVideoFrame, area: PixelRect = wallFrameClipArea, clipWidth: Double = roomClipWidth) -> ScreenRect {
    let scale = video.width / clipWidth
    return ScreenRect(
        left: video.left + Double(area.left) * scale,
        top: video.top + Double(area.top) * scale,
        right: video.left + Double(area.right) * scale,
        bottom: video.top + Double(area.bottom) * scale
    )
}

/// Whether (`x`, `y`) (container units) is on the wall frame shown in `video`.
public func isOnWallFrame(x: Double, y: Double, video: RoomVideoFrame) -> Bool {
    wallFrameArea(video: video).contains(x: x, y: y)
}
