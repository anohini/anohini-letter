import CoreGraphics
import Foundation
import ImageIO

/// The family photo on the wall is decoded about this large (as on Android).
public let wallPhotoDecodePixels = 1_024

/// Largest power-of-two sample size that still leaves both edges at least as large as the
/// target, so drawing the photo at the target size never has to upscale (Android's
/// `sampleSizeFor`).
public func sampleSize(srcWidth: Int, srcHeight: Int, reqWidth: Int, reqHeight: Int) -> Int {
    guard srcWidth > 0, srcHeight > 0, reqWidth > 0, reqHeight > 0 else { return 1 }
    var sample = 1
    while srcWidth / (sample * 2) >= reqWidth && srcHeight / (sample * 2) >= reqHeight {
        sample *= 2
    }
    return sample
}

/// The pixel size of a JPEG (from its header), or nil when it is not a decodable image.
public func imagePixelSize(_ data: Data) -> PixelSize? {
    guard
        let source = CGImageSourceCreateWithData(data as CFData, nil),
        let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
        let width = properties[kCGImagePropertyPixelWidth] as? Int,
        let height = properties[kCGImagePropertyPixelHeight] as? Int,
        width > 0, height > 0
    else { return nil }
    return PixelSize(width: width, height: height)
}

/// Decodes `jpeg` downsampled to about `reqWidth` x `reqHeight` (both edges at least that
/// large, by Android's power-of-two sample size). Call off the main thread. Nil when the
/// bytes are not a decodable image.
public func decodeSampled(_ jpeg: Data, reqWidth: Int, reqHeight: Int) -> CGImage? {
    decode(jpeg) { _ in PixelSize(width: reqWidth, height: reqHeight) }
}

/// Decodes `jpeg` for a frame of `frameWidth` x `frameHeight`, downsampled just enough for
/// the way it will be drawn (`photoFit` on the photo's real size). Nil when undecodable.
public func decodeForFrame(_ jpeg: Data, frameWidth: Int, frameHeight: Int) -> CGImage? {
    decode(jpeg) { size in
        let fit = photoFit(photoWidth: size.width, photoHeight: size.height, frameWidth: frameWidth, frameHeight: frameHeight)
        return decodeTargetSize(photoWidth: size.width, photoHeight: size.height, frameWidth: frameWidth, frameHeight: frameHeight, fit: fit)
    }
}

/// Reads the header, then decodes a thumbnail whose long edge is the source's divided by the
/// sample size (ImageIO's equivalent of `inSampleSize`).
private func decode(_ jpeg: Data, target: (PixelSize) -> PixelSize) -> CGImage? {
    guard let size = imagePixelSize(jpeg), let source = CGImageSourceCreateWithData(jpeg as CFData, nil) else { return nil }
    let wanted = target(size)
    let sample = sampleSize(srcWidth: size.width, srcHeight: size.height, reqWidth: wanted.width, reqHeight: wanted.height)
    let options: [CFString: Any] = [
        kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true,
        kCGImageSourceShouldCacheImmediately: true,
        kCGImageSourceThumbnailMaxPixelSize: max(size.width, size.height) / sample
    ]
    return CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary)
}
