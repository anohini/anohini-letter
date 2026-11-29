import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers
@testable import FamilyCore

@Suite("Photo sizing")
struct PhotoSizingTests {
    @Test("scales the long edge down to 1280, never up")
    func target() {
        #expect(targetSize(width: 4000, height: 3000) == PixelSize(width: 1280, height: 960))
        #expect(targetSize(width: 3000, height: 4000) == PixelSize(width: 960, height: 1280))
        #expect(targetSize(width: 1280, height: 720) == PixelSize(width: 1280, height: 720))
        #expect(targetSize(width: 800, height: 600) == PixelSize(width: 800, height: 600))
        #expect(targetSize(width: 10000, height: 1) == PixelSize(width: 1280, height: 1))
        #expect(targetSize(width: 0, height: 10) == nil)
    }

    @Test("tries qualities 85 down to 45 and stops at the first that fits")
    func ladder() {
        #expect(qualityLadder() == [85, 75, 65, 55, 45])
        var tried: [Int] = []
        let fit = firstJpegWithinLimit(qualityLadder(), limitBytes: 10) { quality in
            tried.append(quality)
            return Array(repeating: 0, count: quality / 5)
        }
        #expect(fit?.quality == 45)
        #expect(tried == [85, 75, 65, 55, 45])
        #expect(firstJpegWithinLimit([85], limitBytes: 1) { _ in [0, 0] } == nil)
        #expect(maxPhotoBytes == 716_800)
    }
}

@Suite("Photo encoder")
struct PhotoEncoderTests {
    /// A `width` x `height` JPEG, red in its stored top-left quarter and blue elsewhere, with
    /// an EXIF orientation, a GPS location and a capture date.
    private func cameraJPEG(width: Int, height: Int, orientation: Int) throws -> Data {
        let context = try #require(CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        context.setFillColor(red: 0, green: 0, blue: 1, alpha: 1)
        context.fill(CGRect(x: 0, y: 0, width: width, height: height))
        context.setFillColor(red: 1, green: 0, blue: 0, alpha: 1)
        // Core Graphics' origin is the bottom-left: the stored top-left quarter is up here.
        context.fill(CGRect(x: 0, y: height / 2, width: width / 2, height: height / 2))
        let image = try #require(context.makeImage())
        let output = NSMutableData()
        let destination = try #require(CGImageDestinationCreateWithData(output as CFMutableData, UTType.jpeg.identifier as CFString, 1, nil))
        let properties: [CFString: Any] = [
            kCGImagePropertyOrientation: orientation,
            kCGImagePropertyGPSDictionary: [kCGImagePropertyGPSLatitude: 35.68, kCGImagePropertyGPSLongitude: 139.76],
            kCGImagePropertyExifDictionary: [kCGImagePropertyExifDateTimeOriginal: "2026:11:29 10:00:00"]
        ]
        CGImageDestinationAddImage(destination, image, properties as CFDictionary)
        #expect(CGImageDestinationFinalize(destination))
        return output as Data
    }

    private func properties(_ jpeg: Data) throws -> [CFString: Any] {
        let source = try #require(CGImageSourceCreateWithData(jpeg as CFData, nil))
        return try #require(CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any])
    }

    /// The red share of the pixel at (`x`, `y`) from the top-left of the decoded `jpeg`.
    private func isRed(_ jpeg: Data, x: Int, y: Int) throws -> Bool {
        let source = try #require(CGImageSourceCreateWithData(jpeg as CFData, nil))
        let image = try #require(CGImageSourceCreateImageAtIndex(source, 0, nil))
        var pixel = [UInt8](repeating: 0, count: 4)
        let context = try #require(CGContext(
            data: &pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4,
            space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        context.draw(image, in: CGRect(x: -x, y: -(image.height - 1 - y), width: image.width, height: image.height))
        return pixel[0] > 200 && pixel[2] < 60
    }

    @Test("turns the photo upright, 1280 on the long edge, without location or camera data")
    func uprightAndStripped() throws {
        let input = try cameraJPEG(width: 2400, height: 1800, orientation: 6)
        #expect(try properties(input)[kCGImagePropertyGPSDictionary] != nil)
        let encoded = try ImageIOPhotoEncoder().encode(input)
        #expect(encoded.width == 960)
        #expect(encoded.height == 1280)
        #expect(encoded.jpeg.count <= maxPhotoBytes)
        let output = try properties(encoded.jpeg)
        #expect(output[kCGImagePropertyGPSDictionary] == nil)
        let exif = output[kCGImagePropertyExifDictionary] as? [CFString: Any]
        #expect(exif?[kCGImagePropertyExifDateTimeOriginal] == nil)
        #expect((output[kCGImagePropertyOrientation] as? Int ?? 1) == 1)
        // Orientation 6 turns the stored image a quarter clockwise: its red top-left goes top-right.
        #expect(try isRed(encoded.jpeg, x: encoded.width - 10, y: 10))
        #expect(try !isRed(encoded.jpeg, x: 10, y: 10))
    }

    @Test("a small photo keeps its size")
    func small() throws {
        let encoded = try ImageIOPhotoEncoder().encode(try cameraJPEG(width: 800, height: 600, orientation: 1))
        #expect(encoded.width == 800)
        #expect(encoded.height == 600)
    }

    @Test("too large even at the lowest quality, or not an image")
    func failures() throws {
        let input = try cameraJPEG(width: 800, height: 600, orientation: 1)
        #expect(throws: PhotoError.tooLarge) { try ImageIOPhotoEncoder(limitBytes: 100).encode(input) }
        #expect(throws: PhotoError.unreadable) { try ImageIOPhotoEncoder().encode(Data("not an image".utf8)) }
        #expect(throws: PhotoError.unreadable) { try ImageIOPhotoEncoder().encode(Data()) }
    }

    @Test("decodes a photo for showing, at most the asked size")
    func decodesForShowing() throws {
        let input = try cameraJPEG(width: 2400, height: 1800, orientation: 1)
        let image = try #require(downsampledImage(input, maxPixel: 512))
        #expect(max(image.width, image.height) == 512)
        #expect(downsampledImage(Data("x".utf8), maxPixel: 512) == nil)
    }
}
