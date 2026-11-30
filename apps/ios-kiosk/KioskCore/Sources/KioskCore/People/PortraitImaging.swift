import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

/// The image could not be read or encoded, or even its smallest, lowest-quality JPEG is over
/// the limit.
public enum PortraitImagingError: Error, Equatable, Sendable {
    case unreadable
    case tooLarge
}

/// The "Add a person" shot as kept for the person: `frame` (upright, in memory) cropped to
/// `crop` (their head and shoulders; nil keeps the whole frame), at most `facePhotoEdgePx` on
/// the long edge, as a JPEG within `maxFaceJpegBytes` with no metadata. Call off the main
/// thread. The frame is not kept.
public func facePhotoJpeg(_ frame: CGImage, crop: ImageRect?) throws -> Data {
    let cropped = try crop.map { rect -> CGImage in
        let bounds = CGRect(x: rect.x, y: rect.y, width: rect.width, height: rect.height)
        guard let image = frame.cropping(to: bounds) else { throw PortraitImagingError.unreadable }
        return image
    } ?? frame
    return try fittedJpeg(cropped, maxEdge: facePhotoEdgePx, limitBytes: maxFaceJpegBytes)
}

/// The model's drawing (PNG or JPEG bytes) as the stored portrait: upright, scaled down to
/// `maxEdge` (then smaller if needed), compressed from quality 85 down until it fits
/// `limitBytes`, with no metadata. Call off the main thread.
public func fitDrawing(_ imageData: Data, maxEdge: Int = portraitEdgePx, limitBytes: Int = maxPortraitJpegBytes) throws -> Data {
    guard let source = CGImageSourceCreateWithData(imageData as CFData, [kCGImageSourceShouldCache: false] as CFDictionary),
          CGImageSourceGetCount(source) > 0,
          let upright = CGImageSourceCreateThumbnailAtIndex(source, 0, uprightOptions(maxPixel: max(maxEdge, 1)))
    else { throw PortraitImagingError.unreadable }
    return try fittedJpeg(upright, maxEdge: maxEdge, limitBytes: limitBytes)
}

/// `image` as the first JPEG of `jpegSizes` and `jpegQualities` within `limitBytes`, without metadata.
func fittedJpeg(_ image: CGImage, maxEdge: Int, limitBytes: Int) throws -> Data {
    let fitted = try firstJpegWithinLimit(width: image.width, height: image.height, maxEdge: maxEdge, limitBytes: limitBytes) { size, quality in
        let scaled = try scaledImage(image, to: size)
        guard let bytes = strippingJpegMetadata(try jpegBytes(scaled, quality: quality)) else {
            throw PortraitImagingError.unreadable
        }
        return bytes
    }
    guard let fitted else { throw PortraitImagingError.tooLarge }
    return fitted
}

/// Upright pixels (EXIF orientation applied), `maxPixel` on the long edge, never larger than the image.
private func uprightOptions(maxPixel: Int) -> CFDictionary {
    [
        kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true,
        kCGImageSourceThumbnailMaxPixelSize: maxPixel,
        kCGImageSourceShouldCacheImmediately: true
    ] as CFDictionary
}

/// `image` drawn at `size` (sRGB, opaque); the image itself when it already is that size.
private func scaledImage(_ image: CGImage, to size: PixelSize) throws -> CGImage {
    if image.width == size.width && image.height == size.height { return image }
    guard let space = CGColorSpace(name: CGColorSpace.sRGB),
          let context = CGContext(
              data: nil,
              width: size.width,
              height: size.height,
              bitsPerComponent: 8,
              bytesPerRow: 0,
              space: space,
              bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
          )
    else { throw PortraitImagingError.unreadable }
    context.interpolationQuality = .high
    context.draw(image, in: CGRect(x: 0, y: 0, width: size.width, height: size.height))
    guard let scaled = context.makeImage() else { throw PortraitImagingError.unreadable }
    return scaled
}

/// `image` as a JPEG at `quality` (0-100).
private func jpegBytes(_ image: CGImage, quality: Int) throws -> [UInt8] {
    let output = NSMutableData()
    guard let destination = CGImageDestinationCreateWithData(output as CFMutableData, UTType.jpeg.identifier as CFString, 1, nil) else {
        throw PortraitImagingError.unreadable
    }
    let properties = [kCGImageDestinationLossyCompressionQuality: Double(quality) / 100] as CFDictionary
    CGImageDestinationAddImage(destination, image, properties)
    guard CGImageDestinationFinalize(destination) else { throw PortraitImagingError.unreadable }
    return [UInt8](output as Data)
}
