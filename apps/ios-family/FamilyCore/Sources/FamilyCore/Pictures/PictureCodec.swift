import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

/// Even the smallest, lowest-quality JPEG of the drawing is over ``maxPictureJpegBytes``,
/// or the model's image could not be decoded.
public enum PictureCodecError: Error, Equatable, Sendable {
    case unreadable
    case tooLarge
}

/// The model's drawing (PNG or JPEG bytes) as a JPEG that fits one Firestore field
/// (``fitPictureJpeg(width:height:maxEdge:limitBytes:encode:)``): scaled down to `maxEdge`
/// (then smaller if needed) and compressed from quality 85 down. The JPEG carries no
/// metadata. Android: `pictures/AndroidPictureCodec.kt` (`fitDrawing`).
public func fitDrawing(_ imageData: Data, maxEdge: Int, limitBytes: Int = maxPictureJpegBytes) throws -> Data {
    guard let source = CGImageSourceCreateWithData(imageData as CFData, [kCGImageSourceShouldCache: false] as CFDictionary),
          CGImageSourceGetCount(source) > 0,
          let upright = uprightSize(source)
    else { throw PictureCodecError.unreadable }
    let fitted = try fitPictureJpeg(width: upright.width, height: upright.height, maxEdge: maxEdge, limitBytes: limitBytes) { size, quality in
        guard let scaled = CGImageSourceCreateThumbnailAtIndex(source, 0, drawingThumbnailOptions(maxPixel: size.longEdge)) else {
            throw PictureCodecError.unreadable
        }
        return try drawingJpegBytes(scaled, quality: quality)
    }
    guard let fitted else { throw PictureCodecError.tooLarge }
    return fitted
}

/// Upright pixels, `maxPixel` on the long edge (never larger than the image).
private func drawingThumbnailOptions(maxPixel: Int) -> CFDictionary {
    [
        kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true,
        kCGImageSourceThumbnailMaxPixelSize: maxPixel,
        kCGImageSourceShouldCacheImmediately: true
    ] as CFDictionary
}

/// `image` as a JPEG at `quality` (0-100), with no metadata at all.
private func drawingJpegBytes(_ image: CGImage, quality: Int) throws -> [UInt8] {
    let output = NSMutableData()
    guard let destination = CGImageDestinationCreateWithData(output as CFMutableData, UTType.jpeg.identifier as CFString, 1, nil) else {
        throw PictureCodecError.unreadable
    }
    let properties = [kCGImageDestinationLossyCompressionQuality: Double(quality) / 100] as CFDictionary
    CGImageDestinationAddImage(destination, image, properties)
    guard CGImageDestinationFinalize(destination) else { throw PictureCodecError.unreadable }
    return [UInt8](output as Data)
}
