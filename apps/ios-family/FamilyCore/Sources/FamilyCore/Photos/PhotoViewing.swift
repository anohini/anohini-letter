/// A pinch zooms the photo in the viewer up to this many times its fitted size.
public let photoMaxZoom = 4.0

/// A size in points.
public struct FittedSize: Equatable, Sendable {
    public let width: Double
    public let height: Double

    public init(width: Double, height: Double) {
        self.width = width
        self.height = height
    }
}

/// The photo the viewer shows: the one tapped (`photoId`) while the family still has it; nil: TODAY.
public func photoToView(_ photos: [SentPhoto], photoId: String?) -> SentPhoto? {
    guard let photoId else { return nil }
    return photos.first { $0.id == photoId }
}

/// A photo of `photoWidth` x `photoHeight` px fitted whole into a viewer of `viewWidth` x
/// `viewHeight`; the viewer's size without one.
public func fittedSize(photoWidth: Int, photoHeight: Int, viewWidth: Double, viewHeight: Double) -> FittedSize {
    guard photoWidth > 0, photoHeight > 0 else { return FittedSize(width: viewWidth, height: viewHeight) }
    let scale = min(viewWidth / Double(photoWidth), viewHeight / Double(photoHeight))
    return FittedSize(width: Double(photoWidth) * scale, height: Double(photoHeight) * scale)
}

/// How the photo in the viewer is zoomed (Android `PhotoZoom`): `scale` times its fitted size
/// (1 to `photoMaxZoom`) about the viewer's middle, moved by `offsetX`, `offsetY`, never
/// further than its edges reach past the viewer's, so a zoomed photo never shows a gap
/// where it could show more of itself.
public struct PhotoZoom: Equatable, Sendable {
    public let scale: Double
    public let offsetX: Double
    public let offsetY: Double

    public init(scale: Double = 1, offsetX: Double = 0, offsetY: Double = 0) {
        self.scale = scale
        self.offsetX = offsetX
        self.offsetY = offsetY
    }

    /// After a pinch by `zoom` and a pan by `panX`, `panY` of a photo `fitted` into a viewer of `viewWidth` x `viewHeight`.
    public func transformed(zoom: Double, panX: Double, panY: Double, fitted: FittedSize, viewWidth: Double, viewHeight: Double) -> PhotoZoom {
        let newScale = min(max(scale * zoom, 1), photoMaxZoom)
        let reachX = max(0, (fitted.width * newScale - viewWidth) / 2)
        let reachY = max(0, (fitted.height * newScale - viewHeight) / 2)
        return PhotoZoom(scale: newScale, offsetX: within(offsetX + panX, reachX), offsetY: within(offsetY + panY, reachY))
    }
}

/// `offset` kept within [-reach, reach]; exactly 0 where the photo cannot move.
private func within(_ offset: Double, _ reach: Double) -> Double {
    reach > 0 ? min(max(offset, -reach), reach) : 0
}
