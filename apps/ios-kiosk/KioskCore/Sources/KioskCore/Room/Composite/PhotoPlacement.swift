/// Frame `index` of `clip`.
public struct ClipFrame: Equatable, Sendable {
    public let clip: String
    public let index: Int

    public init(_ clip: String, _ index: Int) {
        self.clip = clip
        self.index = index
    }
}

/// Where and how the photo goes in one video frame (port of Android's `PhotoPlacement`):
/// `videoToPhoto` maps video pixels to the print's unit square, `alpha` is the fade, and the
/// key (`keyRgb`, used only when `keyed`) keeps non-grey pixels (fingers) as video.
/// `quadWidth` and `quadHeight` (video pixels) size the soft edge.
public struct PhotoPlacement: Equatable, Sendable {
    public let videoToPhoto: Homography
    public let alpha: Float
    public let keyRgb: UInt32
    public let keyed: Bool
    public let quadWidth: Double
    public let quadHeight: Double
}

/// The placement for `frame`, or nil when that frame has no picture area (or no frame).
public func placementAt(_ table: PhotoQuadTable, _ frame: ClipFrame?) -> PhotoPlacement? {
    guard let frame,
          let quadFrame = table.frame(frame.clip, frame.index),
          let homography = Homography.quadToUnitSquare(quadFrame.quad)
    else { return nil }
    return PhotoPlacement(
        videoToPhoto: homography,
        alpha: table.fadeAt(frame.clip, frame.index),
        keyRgb: quadFrame.keyRgb,
        keyed: quadFrame.keyed,
        quadWidth: quadFrame.quad.width,
        quadHeight: quadFrame.quad.height
    )
}

/// A part of a photo, in fractions of its width and height (origin top-left).
public struct CropRect: Equatable, Sendable {
    public let left: Float
    public let top: Float
    public let width: Float
    public let height: Float

    public init(left: Float, top: Float, width: Float, height: Float) {
        self.left = left
        self.top = top
        self.width = width
        self.height = height
    }

    public static let whole = CropRect(left: 0, top: 0, width: 1, height: 1)
}

/// The centred part of a `photoWidth` x `photoHeight` photo with the shape `targetAspect`
/// (width / height), as large as possible: the photo fills the print with no bars. The
/// whole photo when a size is unknown.
public func centreCrop(photoWidth: Int, photoHeight: Int, targetAspect: Float) -> CropRect {
    guard photoWidth > 0, photoHeight > 0, targetAspect > 0 else { return .whole }
    let photoAspect = Float(photoWidth) / Float(photoHeight)
    if photoAspect > targetAspect {
        let width = targetAspect / photoAspect
        return CropRect(left: (1 - width) / 2, top: 0, width: width, height: 1)
    }
    let height = photoAspect / targetAspect
    return CropRect(left: 0, top: (1 - height) / 2, width: 1, height: height)
}

/// `quad` (clip pixels) where the clip is shown in `frame` (container units).
public func quadInFrame(_ quad: ClipQuad, _ frame: RoomVideoFrame, clipWidth: Double = roomClipWidth) -> ClipQuad {
    let scale = frame.width / clipWidth
    func shown(_ p: ClipPoint) -> ClipPoint { ClipPoint(frame.left + p.x * scale, frame.top + p.y * scale) }
    return ClipQuad(topLeft: shown(quad.topLeft), topRight: shown(quad.topRight), bottomRight: shown(quad.bottomRight), bottomLeft: shown(quad.bottomLeft))
}
