import CoreGraphics
import CoreVideo
import KioskCore

/// A camera frame in a bi-planar 4:2:0 pixel buffer ("420f"); plane 0 is the luma.
struct PixelBufferFrame: AnalyzableFrame {
    let buffer: CVPixelBuffer
    let scaler: FrameScaler

    /// Samples the Y plane down to about 80 px wide. The buffer is only read, while locked.
    func luma() -> LumaFrame? {
        guard CVPixelBufferGetPlaneCount(buffer) >= 1 else { return nil }
        CVPixelBufferLockBaseAddress(buffer, .readOnly)
        defer { CVPixelBufferUnlockBaseAddress(buffer, .readOnly) }
        guard let base = CVPixelBufferGetBaseAddressOfPlane(buffer, 0) else { return nil }
        let width = CVPixelBufferGetWidthOfPlane(buffer, 0)
        let height = CVPixelBufferGetHeightOfPlane(buffer, 0)
        let rowStride = CVPixelBufferGetBytesPerRowOfPlane(buffer, 0)
        let plane = UnsafeRawBufferPointer(start: base, count: rowStride * height)
        return downsampleLuma(plane: plane, width: width, height: height, rowStride: rowStride, step: lumaStep(width: width))
    }

    func uprightImage() throws -> CGImage {
        try scaler.image(from: buffer)
    }
}
