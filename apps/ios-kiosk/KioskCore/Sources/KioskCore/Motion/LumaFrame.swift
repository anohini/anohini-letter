/// A small, downsampled grayscale (luma) frame used only for motion detection and the
/// room's light (port of Android's `LumaFrame`). `pixels` holds 8-bit values, row-major,
/// `width * height` long. Nothing of the picture is kept beyond the next comparison.
public struct LumaFrame: Equatable, Sendable {
    public let width: Int
    public let height: Int
    public let pixels: [UInt8]

    /// Nil when the frame is empty or the pixel count does not match the size.
    public init?(width: Int, height: Int, pixels: [UInt8]) {
        guard width > 0, height > 0, pixels.count == width * height else { return nil }
        self.width = width
        self.height = height
        self.pixels = pixels
    }

    public func sameSize(as other: LumaFrame) -> Bool {
        width == other.width && height == other.height
    }

    /// The mean luma, 0 (black) to 255 (white): how bright the room looks to the camera.
    public var meanLuma: Float {
        let sum = pixels.reduce(0) { $0 + Int($1) }
        return Float(sum) / Float(pixels.count)
    }
}

/// Width of the luma grid used for differencing (640 px wide frames are sampled every 8 px).
public let lumaTargetWidth = 80

/// Sampling step that brings `width` down to roughly `targetWidth`.
public func lumaStep(width: Int, targetWidth: Int = lumaTargetWidth) -> Int {
    max(1, width / targetWidth)
}

/// Samples every `step`-th pixel of every `step`-th row from a Y plane, honouring
/// `rowStride` (row padding) and `pixelStride`. Nil when the plane is too small.
public func downsampleLuma(
    plane: UnsafeRawBufferPointer,
    width: Int,
    height: Int,
    rowStride: Int,
    pixelStride: Int = 1,
    step: Int
) -> LumaFrame? {
    guard step >= 1, width > 0, height > 0 else { return nil }
    let outWidth = max(1, width / step)
    let outHeight = max(1, height / step)
    let lastIndex = ((outHeight - 1) * step) * rowStride + ((outWidth - 1) * step) * pixelStride
    guard lastIndex < plane.count else { return nil }
    let pixels = (0..<(outWidth * outHeight)).map { index in
        let row = (index / outWidth) * step
        let column = (index % outWidth) * step
        return plane[row * rowStride + column * pixelStride]
    }
    return LumaFrame(width: outWidth, height: outHeight, pixels: pixels)
}
