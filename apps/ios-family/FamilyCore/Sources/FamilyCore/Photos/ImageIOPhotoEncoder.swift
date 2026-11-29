import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

/// Decodes a picked image (JPEG, HEIC, PNG, ...) downsampled, turned upright, at most
/// `maxEdge` on the long edge, and re-encodes it as JPEG under `limitBytes` (Android
/// `AndroidPhotoEncoder`). Only the pixels are written: EXIF, GPS location and camera data
/// never leave the phone. The orientation tag is read only to turn the pixels upright.
public struct ImageIOPhotoEncoder: PhotoEncoder {
    private let maxEdge: Int
    private let limitBytes: Int

    public init(maxEdge: Int = maxPhotoEdgePx, limitBytes: Int = maxPhotoBytes) {
        self.maxEdge = maxEdge
        self.limitBytes = limitBytes
    }

    public func encode(_ data: Data) throws -> EncodedPhoto {
        guard let source = CGImageSourceCreateWithData(data as CFData, [kCGImageSourceShouldCache: false] as CFDictionary),
              CGImageSourceGetCount(source) > 0,
              let upright = uprightSize(source),
              let target = targetSize(width: upright.width, height: upright.height, maxEdge: maxEdge),
              let image = CGImageSourceCreateThumbnailAtIndex(source, 0, thumbnailOptions(maxPixel: target.longEdge))
        else { throw PhotoError.unreadable }
        let fit = try firstJpegWithinLimit(qualityLadder(), limitBytes: limitBytes) { quality in
            try jpegBytes(image, quality: quality)
        }
        guard let fit else { throw PhotoError.tooLarge }
        return EncodedPhoto(jpeg: Data(fit.bytes), width: image.width, height: image.height)
    }
}

/// The image's size once turned upright (EXIF orientations 5-8 swap width and height).
func uprightSize(_ source: CGImageSource) -> PixelSize? {
    guard let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
          let width = (properties[kCGImagePropertyPixelWidth] as? NSNumber)?.intValue,
          let height = (properties[kCGImagePropertyPixelHeight] as? NSNumber)?.intValue,
          width > 0, height > 0
    else { return nil }
    let orientation = (properties[kCGImagePropertyOrientation] as? NSNumber)?.intValue ?? 1
    return (5...8).contains(orientation) ? PixelSize(width: height, height: width) : PixelSize(width: width, height: height)
}

/// Upright pixels, `maxPixel` on the long edge (never larger than the image).
private func thumbnailOptions(maxPixel: Int) -> CFDictionary {
    [
        kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true,
        kCGImageSourceThumbnailMaxPixelSize: maxPixel,
        kCGImageSourceShouldCacheImmediately: true
    ] as CFDictionary
}

/// `image` as a JPEG at `quality` (0-100), with no metadata at all.
private func jpegBytes(_ image: CGImage, quality: Int) throws -> [UInt8] {
    let output = NSMutableData()
    guard let destination = CGImageDestinationCreateWithData(output as CFMutableData, UTType.jpeg.identifier as CFString, 1, nil) else {
        throw PhotoError.unreadable
    }
    let properties = [kCGImageDestinationLossyCompressionQuality: Double(quality) / 100] as CFDictionary
    CGImageDestinationAddImage(destination, image, properties)
    guard CGImageDestinationFinalize(destination) else { throw PhotoError.unreadable }
    return [UInt8](output as Data)
}

/// A JPEG (or any image) decoded off the main thread at most `maxPixel` on the long edge, for
/// showing a photo or a thumbnail; nil when it cannot be read.
public func downsampledImage(_ data: Data, maxPixel: Int) -> CGImage? {
    guard let source = CGImageSourceCreateWithData(data as CFData, [kCGImageSourceShouldCache: false] as CFDictionary),
          let upright = uprightSize(source)
    else { return nil }
    return CGImageSourceCreateThumbnailAtIndex(source, 0, thumbnailOptions(maxPixel: min(maxPixel, upright.longEdge)))
}
