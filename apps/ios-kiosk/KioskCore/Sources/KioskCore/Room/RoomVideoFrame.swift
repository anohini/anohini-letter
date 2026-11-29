/// The plain wall of Ano's room (0xRRGGBB), sampled from the clips just below their top
/// edge. Not a brand token: it only extends the clips' own wall above (or beside) the video.
public let roomWallRGB: UInt32 = 0xECD4CC

/// The wall of the night room (0xRRGGBB), sampled the same way from the night clip
/// (D-night-to-r17b: every frame agrees, the lamp on or off; r15-to-r17 before it had the same
/// wall). Not a brand token.
public let roomNightWallRGB: UInt32 = 0x392F4A

/// The wall colour to extend above the video (0xRRGGBB), and whether the whole room is
/// `dimmed` (veiled like the photos at night).
public struct RoomWall: Equatable, Sendable {
    public let rgb: UInt32
    public let dimmed: Bool

    public init(rgb: UInt32, dimmed: Bool) {
        self.rgb = rgb
        self.dimmed = dimmed
    }
}

/// The wall while the room shows the `night` or the day (port of Android's `roomWall`):
/// `night` is the room's shown phase (the theme follows it too), so the wall changes on the
/// frame the picture does. Without night clips the day clips play on under the day wall, dimmed.
public func roomWall(night: Bool, hasNightClips: Bool) -> RoomWall {
    if night && hasNightClips { return RoomWall(rgb: roomNightWallRGB, dimmed: false) }
    return RoomWall(rgb: roomWallRGB, dimmed: night)
}

/// Clip size after the import crops the ceiling trim (724 x 1284, top 48 px dropped).
public let roomClipWidth: Double = 724
public let roomClipHeight: Double = 1236

/// The wall-to-video gradient hides the seam over this share of the video's height.
public let roomSeamFraction: Double = 0.08

/// The information block (clock, cards) stops this far above the wall frame (points).
public let roomInfoFrameMargin: Double = 8

/// The top of the wall frame in the cropped clip (clip pixels, about 14.4% down), from the
/// frame's plate rect through the clip mapping.
public let wallFrameClipTop: Double = Double(PlateMapping.toClip(Motion2WallFrame.plateFrame).top)

/// Where the video sits in its container, in the container's units (points or pixels).
public struct RoomVideoFrame: Equatable, Sendable {
    public let left: Double
    public let top: Double
    public let width: Double
    public let height: Double

    public init(left: Double, top: Double, width: Double, height: Double) {
        self.left = left
        self.top = top
        self.width = width
        self.height = height
    }

    /// Height of the gradient from the wall colour over the top of the video.
    public var seamHeight: Double { height * roomSeamFraction }

    /// The top edge of the wall frame (where it hangs, whether or not a photo hangs now).
    public var wallFrameTop: Double { top + height * wallFrameClipTop / roomClipHeight }

    /// The lowest the information block may reach, from the container top (container in
    /// points): `roomInfoFrameMargin` above the wall frame, so nothing covers it.
    public var infoMaxBottom: Double { wallFrameTop - roomInfoFrameMargin }
}

/// Fits the clip to the container width with no side crop, aligned to the bottom, so Ano is
/// whole and the wall continues above her (port of Android's `roomVideoFrame`). On a screen
/// wider than the clip, the clip fits the height instead and is centred.
public func roomVideoFrame(
    containerWidth: Double,
    containerHeight: Double,
    clipWidth: Double = roomClipWidth,
    clipHeight: Double = roomClipHeight
) -> RoomVideoFrame {
    let widthFitHeight = containerWidth * clipHeight / clipWidth
    if widthFitHeight <= containerHeight {
        return RoomVideoFrame(left: 0, top: containerHeight - widthFitHeight, width: containerWidth, height: widthFitHeight)
    }
    let heightFitWidth = containerHeight * clipWidth / clipHeight
    return RoomVideoFrame(left: (containerWidth - heightFitWidth) / 2, top: 0, width: heightFitWidth, height: containerHeight)
}
