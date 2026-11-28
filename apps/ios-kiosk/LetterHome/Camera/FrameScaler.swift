import CoreImage
import CoreVideo
import KioskCore

/// Turns one camera buffer into a downscaled `CGImage` (long edge 768, as on Android),
/// in memory only.
struct FrameScaler: @unchecked Sendable {
    // CIContext is thread-safe; it is reused because creating one is expensive.
    private let context = CIContext()

    func image(from pixelBuffer: CVPixelBuffer) throws -> CGImage {
        let source = CIImage(cvPixelBuffer: pixelBuffer)
        let width = Int(source.extent.width)
        let height = Int(source.extent.height)
        let target = scaledFrameSize(width: width, height: height)
        let scaled = target.width == width
            ? source
            : source.applyingFilter("CILanczosScaleTransform", parameters: [
                kCIInputScaleKey: Double(target.width) / Double(width),
                kCIInputAspectRatioKey: 1.0
            ])
        let bounds = CGRect(x: 0, y: 0, width: target.width, height: target.height)
        guard let image = context.createCGImage(scaled, from: bounds.offsetBy(dx: scaled.extent.minX, dy: scaled.extent.minY)) else {
            throw CameraError.conversionFailed
        }
        return image
    }
}
