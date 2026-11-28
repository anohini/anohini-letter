/// Long edge, in pixels, of the frame handed to the caption model (same as Android).
public let captionFrameLongEdge = 768

public struct FrameSize: Equatable, Sendable {
    public let width: Int
    public let height: Int

    public init(width: Int, height: Int) {
        self.width = width
        self.height = height
    }
}

/// Target size that fits `maxLongEdge` while keeping aspect ratio. Never upscales.
public func scaledFrameSize(width: Int, height: Int, maxLongEdge: Int = captionFrameLongEdge) -> FrameSize {
    let longEdge = max(width, height)
    guard longEdge > maxLongEdge else { return FrameSize(width: width, height: height) }
    let scale = Double(maxLongEdge) / Double(longEdge)
    return FrameSize(
        width: max(1, Int((Double(width) * scale).rounded())),
        height: max(1, Int((Double(height) * scale).rounded()))
    )
}
