/// Aspect ratios may differ by up to this share and still be center-cropped (as on Android).
private let cropAspectTolerance = 0.30

/// How a family photo fills the frame.
public enum PhotoFit: Sendable {
    /// Close to the frame's shape: fill the frame and trim the edges.
    case crop
    /// A different shape: show it whole over a blurred, cropped copy of itself.
    case fitWithBackdrop
}

public struct PixelSize: Equatable, Sendable {
    public let width: Int
    public let height: Int

    public init(width: Int, height: Int) {
        self.width = width
        self.height = height
    }
}

/// `.crop` only when photo and frame have nearly the same aspect ratio.
public func photoFit(photoWidth: Int, photoHeight: Int, frameWidth: Int, frameHeight: Int) -> PhotoFit {
    guard photoWidth > 0, photoHeight > 0, frameWidth > 0, frameHeight > 0 else { return .crop }
    let photoAspect = Double(photoWidth) / Double(photoHeight)
    let frameAspect = Double(frameWidth) / Double(frameHeight)
    let difference = max(photoAspect, frameAspect) / min(photoAspect, frameAspect) - 1
    return difference > cropAspectTolerance ? .fitWithBackdrop : .crop
}

/// The smallest size the photo must keep after decoding: crop covers the frame; fit only
/// needs the size the whole photo is drawn at.
public func decodeTargetSize(photoWidth: Int, photoHeight: Int, frameWidth: Int, frameHeight: Int, fit: PhotoFit) -> PixelSize {
    guard fit == .fitWithBackdrop, photoWidth > 0, photoHeight > 0 else { return PixelSize(width: frameWidth, height: frameHeight) }
    let scale = min(Double(frameWidth) / Double(photoWidth), Double(frameHeight) / Double(photoHeight))
    return PixelSize(
        width: max(1, Int((Double(photoWidth) * scale).rounded())),
        height: max(1, Int((Double(photoHeight) * scale).rounded()))
    )
}
