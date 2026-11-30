/// A rectangle in image pixels, origin at the top left.
public struct ImageRect: Equatable, Sendable {
    public let x: Int
    public let y: Int
    public let width: Int
    public let height: Int

    public init(x: Int, y: Int, width: Int, height: Int) {
        self.x = x
        self.y = y
        self.width = width
        self.height = height
    }

    public var maxX: Int { x + width }
    public var maxY: Int { y + height }

    public func contains(_ other: ImageRect) -> Bool {
        other.x >= x && other.y >= y && other.maxX <= maxX && other.maxY <= maxY
    }
}

/// The head-and-shoulders crop is this many face widths wide...
private let cropFaceWidths = 2.6
/// ...upright 3:4, like the camera's portrait frame...
private let cropHeightPerWidth = 4.0 / 3.0
/// ...with this much of a face height above the face box for the hair.
private let hairFaceHeights = 0.5

/// The face photo kept for a person: their head and shoulders around the one detected
/// `face`, upright 3:4, shifted (and if needed shrunk) to lie inside the image and keep the
/// face in view. Nil for an empty face box or image.
public func headAndShouldersCrop(face: ImageRect, imageWidth: Int, imageHeight: Int) -> ImageRect? {
    guard face.width > 0, face.height > 0, imageWidth > 0, imageHeight > 0 else { return nil }
    let wantedWidth = Double(face.width) * cropFaceWidths
    let scale = min(1, Double(imageWidth) / wantedWidth, Double(imageHeight) / (wantedWidth * cropHeightPerWidth))
    let width = max(1, min(imageWidth, Int((wantedWidth * scale).rounded())))
    let height = max(1, min(imageHeight, Int((wantedWidth * cropHeightPerWidth * scale).rounded())))
    let centreX = Double(face.x) + Double(face.width) / 2
    let left = clamp(Int((centreX - Double(width) / 2).rounded()), lower: 0, upper: imageWidth - width)
    let wantedTop = Int((Double(face.y) - Double(face.height) * hairFaceHeights).rounded())
    // The face's bottom stays in view when the crop is short; then the hair gives way.
    let top = clamp(max(min(wantedTop, face.y), face.maxY - height), lower: 0, upper: imageHeight - height)
    return ImageRect(x: left, y: top, width: width, height: height)
}

private func clamp(_ value: Int, lower: Int, upper: Int) -> Int {
    min(max(value, lower), max(lower, upper))
}
