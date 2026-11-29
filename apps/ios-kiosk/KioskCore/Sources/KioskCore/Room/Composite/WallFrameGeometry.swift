/// A rectangle in pixels (right and bottom exclusive).
public struct PixelRect: Equatable, Sendable {
    public let left: Float
    public let top: Float
    public let right: Float
    public let bottom: Float

    public init(left: Float, top: Float, right: Float, bottom: Float) {
        self.left = left
        self.top = top
        self.right = right
        self.bottom = bottom
    }

    public var width: Float { right - left }
    public var height: Float { bottom - top }
}

/// The keyframe plates (941 x 1672) are the clips before Kling's resize to 724 x 1284 and
/// the import's 48 px top crop; plate pixels map to clip pixels by that plain scale and shift.
public enum PlateMapping {
    public static let plateWidth: Float = 941
    public static let plateHeight: Float = 1672
    public static let sourceClipHeight: Float = 1284
    public static let clipCropTop: Float = 48

    private static let scaleX = Float(roomClipWidth) / plateWidth
    private static let scaleY = sourceClipHeight / plateHeight

    public static func toClip(_ rect: PixelRect) -> PixelRect {
        PixelRect(
            left: rect.left * scaleX,
            top: rect.top * scaleY - clipCropTop,
            right: rect.right * scaleX,
            bottom: rect.bottom * scaleY - clipCropTop
        )
    }
}

/// Where the static wall frame goes in the clip (clip pixels): `box` is the area of the
/// overlay image (frame, mat, shadow); the photo is mapped onto `photoQuad` (the last
/// tracked quad of the hang clip, so it continues exactly where the clip's composite left
/// it). Inside `cover` the wall matte is ignored: the static nail there is always covered.
public struct WallFrameGeometry: Equatable, Sendable {
    public let box: PixelRect
    public let photoQuad: PixelRect
    public let cover: PixelRect

    public init(box: PixelRect, photoQuad: PixelRect, cover: PixelRect) {
        self.box = box
        self.photoQuad = photoQuad
        self.cover = cover
    }
}

/// The motion-2 frame on the wall (r19-desk-with-frame.png), in plate pixels: the overlay
/// image's area and its transparent picture hole (build-wall-frame-overlay.py, BOX and
/// HOLE), and the nail with a margin.
public enum Motion2WallFrame {
    public static let plateBox = PixelRect(left: 87, top: 299, right: 881, bottom: 935)
    public static let plateHole = PixelRect(left: 137, top: 378, right: 804, bottom: 854)
    public static let plateNail = PixelRect(left: 437, top: 535, right: 511, bottom: 585)

    /// The hung frame's outer edge as it shows in the video, shadow included: nothing of the
    /// room's text may come down to it.
    public static let plateFrame = PixelRect(left: 54, top: 294, right: 886, bottom: 931)

    /// The print's shape by the overlay's picture hole: the fallback without the tracked hang quad.
    public static let holePrintAspect: Float = printAspectOf(PlateMapping.toClip(plateHole))

    /// The frame's picture is one flat neutral grey in every clip (the tracker's target grey;
    /// its tracked keys are 125 to 128 on every channel while it faces the room). As she
    /// carries the frame out, its front turns away from the light and its grey darkens and
    /// warms (to about 108, 98, 94) before the frame is edge on; after that the tracker
    /// follows its back board, a grey as dark and warm (about 108, 98, 94) that never shows
    /// the picture's grey. So a key alone cannot tell the two apart; the run of frames can.
    public static let pictureGrey: UInt32 = 0x7F7F7F
    public static let pictureKeyTolerance = 10

    /// The tracked quads of the frame clips where they show the picture: every run of quads
    /// that shows the picture's grey somewhere, whole (the front turning away included, to its
    /// last frame), and none of a run that never does (the back of the frame), so the photo
    /// is drawn on the front only (see `PhotoQuadTable.keepingPicture`).
    public static func pictureQuads(_ tracked: PhotoQuadTable) -> PhotoQuadTable {
        tracked.keepingPicture(grey: pictureGrey, tolerance: pictureKeyTolerance)
    }

    /// The hung frame's geometry in clip pixels, with the photo on `photoQuad` (clip pixels).
    public static func geometry(photoQuad: PixelRect) -> WallFrameGeometry {
        WallFrameGeometry(box: PlateMapping.toClip(plateBox), photoQuad: photoQuad, cover: PlateMapping.toClip(plateNail))
    }

    /// The picture hole in the coordinates of the overlay images (plate pixels from the box's corner).
    public static var holeInBox: PixelRect {
        PixelRect(
            left: plateHole.left - plateBox.left,
            top: plateHole.top - plateBox.top,
            right: plateHole.right - plateBox.left,
            bottom: plateHole.bottom - plateBox.top
        )
    }
}

/// The shape (width / height) of the print on `photoQuad`: the photo is cropped (or matted) to it.
public func printAspectOf(_ photoQuad: PixelRect) -> Float { photoQuad.width / photoQuad.height }

extension ClipQuad {
    /// The axis-aligned bounds (the hung frame is not rotated).
    public func bounds() -> PixelRect {
        let xs = corners.map(\.x)
        let ys = corners.map(\.y)
        return PixelRect(left: Float(xs.min()!), top: Float(ys.min()!), right: Float(xs.max()!), bottom: Float(ys.max()!))
    }
}

/// Wall matte: a colour distance (RGB, 0..1) to the wall plate up to `low` is bare wall;
/// beyond `high`, something in front.
public struct WallMatch: Equatable, Sendable {
    public let low: Float
    public let high: Float

    /// Nil unless 0 <= low <= high.
    public init?(low: Float = 0.06, high: Float = 0.14) {
        guard low >= 0, low <= high else { return nil }
        self.low = low
        self.high = high
    }

    public static let standard = WallMatch()!
}

/// The mean colour ratio `lit` / `reference` (0xAARRGGBB pixels of the same size, `width`
/// wide) over `area`: the tint that gives a photo the lighting of `lit`. Nil when the sizes differ.
public func meanColourRatio(lit: [UInt32], reference: [UInt32], width: Int, area: PixelRect) -> [Float]? {
    guard lit.count == reference.count else { return nil }
    var sums = [Double](repeating: 0, count: 3)
    var count = 0
    for y in Int(area.top)..<max(Int(area.top), Int(area.bottom)) {
        for x in Int(area.left)..<max(Int(area.left), Int(area.right)) {
            let i = y * width + x
            guard lit.indices.contains(i) else { continue }
            for c in 0..<3 {
                let shift = UInt32(16 - 8 * c)
                let l = Double((lit[i] >> shift) & 0xFF)
                let r = Double(max((reference[i] >> shift) & 0xFF, 1))
                sums[c] += l / r
            }
            count += 1
        }
    }
    if count == 0 { return [1, 1, 1] }
    return sums.map { Float($0 / Double(count)).clamped(to: 0...1) }
}

extension Float {
    fileprivate func clamped(to range: ClosedRange<Float>) -> Float { Swift.min(Swift.max(self, range.lowerBound), range.upperBound) }
}

/// Where the photo of the hung frame goes (clip pixels): the last tracked quad of the hang
/// clip (`hangClip`), so the static overlay continues exactly where the clip's composite
/// left it; the overlay's picture hole without one.
public func hungPhotoQuad(_ table: PhotoQuadTable, hangClip: String) -> PixelRect {
    let count = table.frameCount(hangClip)
    if count > 0, let last = table.frame(hangClip, count - 1) { return last.quad.bounds() }
    return PlateMapping.toClip(Motion2WallFrame.plateHole)
}
