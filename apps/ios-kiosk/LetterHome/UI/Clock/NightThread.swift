import CoreImage
import CoreImage.CIFilterBuiltins
import KioskCore
import UIKit

/// The embroidered digits re-dyed in Soft Silver thread for the night (Android's
/// `threadRecolorMatrix` through a colour filter): the same matrix through Core Image's
/// `CIColorMatrix`, worked in sRGB-encoded values as Android does, so luminance L becomes
/// `SoftSilver * (0.45 + 0.55 * L / 110)` with the stitch shading kept. Made once per glyph.
@MainActor
enum NightThread {
    private static let sRGB = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()
    private static let context = CIContext(options: [.workingColorSpace: sRGB, .outputColorSpace: sRGB])
    private static let vectors = threadRecolorVectors(target: roomClockNightThread)
    private static var dyed: [String: UIImage] = [:]

    /// The picture `name` in silver thread, or nil when it is missing.
    static func image(_ name: String) -> UIImage? {
        if let cached = dyed[name] { return cached }
        guard let source = AndroidAsset.image(name), let result = recolor(source) else { return nil }
        dyed[name] = result
        return result
    }

    private static func recolor(_ source: UIImage) -> UIImage? {
        guard let input = source.cgImage else { return nil }
        let filter = CIFilter.colorMatrix()
        filter.inputImage = CIImage(cgImage: input)
        filter.rVector = vector(vectors.red)
        filter.gVector = vector(vectors.green)
        filter.bVector = vector(vectors.blue)
        filter.aVector = vector(vectors.alpha)
        filter.biasVector = vector(vectors.bias)
        guard let output = filter.outputImage,
              let image = context.createCGImage(output, from: output.extent, format: .RGBA8, colorSpace: sRGB)
        else { return nil }
        return UIImage(cgImage: image, scale: source.scale, orientation: .up)
    }

    private static func vector(_ values: [Double]) -> CIVector {
        CIVector(x: values[0], y: values[1], z: values[2], w: values[3])
    }
}
