import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers
@testable import KioskCore

/// An opaque image of `width` x `height`: red over the top `redRows`, blue below, with some
/// noise so JPEGs have a realistic size.
private func testImage(width: Int, height: Int, redRows: Int? = nil, noise: Bool = false) -> CGImage {
    let space = CGColorSpaceCreateDeviceRGB()
    let context = CGContext(data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0, space: space, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    context.setFillColor(red: 0, green: 0, blue: 1, alpha: 1)
    context.fill(CGRect(x: 0, y: 0, width: width, height: height))
    let red = redRows ?? height / 2
    // Core Graphics draws bottom-up: the image's top rows are at the context's top.
    context.setFillColor(red: 1, green: 0, blue: 0, alpha: 1)
    context.fill(CGRect(x: 0, y: height - red, width: width, height: red))
    if noise {
        var seed: UInt64 = 42
        for y in stride(from: 0, to: height, by: 4) {
            for x in stride(from: 0, to: width, by: 4) {
                seed = seed &* 6364136223846793005 &+ 1442695040888963407
                let value = CGFloat(seed >> 56) / 255
                context.setFillColor(red: value, green: 1 - value, blue: value / 2, alpha: 1)
                context.fill(CGRect(x: x, y: y, width: 4, height: 4))
            }
        }
    }
    return context.makeImage()!
}

/// What ImageIO writes for `image`: a JPEG with its Exif and APP13 blocks.
private func imageIOJpeg(_ image: CGImage) -> [UInt8] {
    let output = NSMutableData()
    let destination = CGImageDestinationCreateWithData(output as CFMutableData, UTType.jpeg.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(destination, image, [kCGImageDestinationLossyCompressionQuality: 0.8] as CFDictionary)
    CGImageDestinationFinalize(destination)
    return [UInt8](output as Data)
}

/// The segment markers before the first scan.
private func markers(_ jpeg: [UInt8]) -> [UInt8] {
    var found: [UInt8] = []
    var index = 2
    while index + 3 < jpeg.count, jpeg[index] == 0xFF {
        let marker = jpeg[index + 1]
        found.append(marker)
        if marker == 0xDA { break }
        index += 2 + (Int(jpeg[index + 2]) << 8 | Int(jpeg[index + 3]))
    }
    return found
}

private func properties(_ jpeg: Data) -> [String: Any] {
    let source = CGImageSourceCreateWithData(jpeg as CFData, nil)!
    return CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [String: Any] ?? [:]
}

private func decoded(_ jpeg: Data) -> CGImage? {
    CGImageSourceCreateWithData(jpeg as CFData, nil).flatMap { CGImageSourceCreateImageAtIndex($0, 0, nil) }
}

/// The colour at the image's centre, as (red, blue) 0-255.
private func centreColour(_ image: CGImage) -> (red: Int, blue: Int) {
    var pixel = [UInt8](repeating: 0, count: 4)
    let context = CGContext(data: &pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4, space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    context.draw(image, in: CGRect(x: -CGFloat(image.width) / 2 + 0.5, y: -CGFloat(image.height) / 2 + 0.5, width: CGFloat(image.width), height: CGFloat(image.height)))
    return (Int(pixel[0]), Int(pixel[2]))
}

@Suite("JPEG metadata")
struct JpegMetadataTests {

    @Test("ImageIO's Exif and APP13 blocks are cut; JFIF and the image stay, and it still decodes")
    func strips() throws {
        let original = imageIOJpeg(testImage(width: 64, height: 48))
        #expect(markers(original).contains(0xE1))
        let stripped = try #require(strippingJpegMetadata(original))
        #expect(!markers(stripped).contains(0xE1))
        #expect(!markers(stripped).contains(0xED))
        #expect(markers(stripped).first == 0xE0)
        #expect(markers(stripped).last == 0xDA)
        #expect(properties(Data(stripped))["{Exif}"] == nil)
        #expect(decoded(Data(stripped))?.width == 64)
    }

    @Test("comments and XMP go too; an already clean JPEG is unchanged")
    func comments() throws {
        let clean = try #require(strippingJpegMetadata(imageIOJpeg(testImage(width: 8, height: 8))))
        let withComment = [UInt8](clean.prefix(2)) + [0xFF, 0xFE, 0x00, 0x05, 0x68, 0x69, 0x21] + [UInt8](clean.dropFirst(2))
        #expect(strippingJpegMetadata(withComment) == clean)
        #expect(strippingJpegMetadata(clean) == clean)
    }

    @Test("anything but a well-formed JPEG is nil")
    func malformed() {
        #expect(strippingJpegMetadata([]) == nil)
        #expect(strippingJpegMetadata([0x89, 0x50, 0x4E, 0x47, 0x0D]) == nil)
        #expect(strippingJpegMetadata([0xFF, 0xD8, 0xFF, 0xE1, 0x00, 0x40, 0x00]) == nil)
        #expect(strippingJpegMetadata([0xFF, 0xD8, 0x12, 0x34, 0x56]) == nil)
    }
}

@Suite("Portrait imaging")
struct PortraitImagingTests {

    @Test("the face photo is the head-and-shoulders crop, upright, as a JPEG without metadata")
    func facePhoto() throws {
        // Red over the top 320 rows of a portrait camera frame: the crop of the top half is red.
        let frame = testImage(width: 480, height: 640, redRows: 320)
        let jpeg = try facePhotoJpeg(frame, crop: ImageRect(x: 100, y: 20, width: 240, height: 280))
        #expect(isJpeg(jpeg))
        #expect(jpeg.count <= maxFaceJpegBytes)
        #expect(properties(jpeg)["{Exif}"] == nil)
        let image = try #require(decoded(jpeg))
        #expect(image.width == 240)
        #expect(image.height == 280)
        #expect(centreColour(image).red > 200)
        #expect(centreColour(image).blue < 60)
    }

    @Test("without a crop the whole frame is kept, at most 768 px on the long edge")
    func wholeFrame() throws {
        let jpeg = try facePhotoJpeg(testImage(width: 1536, height: 1152), crop: nil)
        let image = try #require(decoded(jpeg))
        #expect(image.width == 768)
        #expect(image.height == 576)
        #expect(encodeJpegBase64(jpeg).count <= maxFaceBase64Chars)
    }

    @Test("a detailed frame still fits the face field")
    func detailed() throws {
        let jpeg = try facePhotoJpeg(testImage(width: 768, height: 1024, noise: true), crop: nil)
        #expect(jpeg.count <= maxFaceJpegBytes)
        #expect(try #require(decoded(jpeg)).height == 768)
    }

    @Test("the model's drawing is fitted to 768 px and the portrait field, without metadata")
    func drawing() throws {
        let png = NSMutableData()
        let destination = CGImageDestinationCreateWithData(png as CFMutableData, UTType.png.identifier as CFString, 1, nil)!
        CGImageDestinationAddImage(destination, testImage(width: 1024, height: 1024, noise: true), nil)
        CGImageDestinationFinalize(destination)
        let jpeg = try fitDrawing(png as Data)
        #expect(isJpeg(jpeg))
        #expect(jpeg.count <= maxPortraitJpegBytes)
        #expect(properties(jpeg)["{Exif}"] == nil)
        #expect(try #require(decoded(jpeg)).width == 768)
    }

    @Test("a drawing that cannot fit, or cannot be read, is an error")
    func drawingErrors() {
        let jpeg = Data(imageIOJpeg(testImage(width: 64, height: 64, noise: true)))
        #expect(throws: PortraitImagingError.tooLarge) { try fitDrawing(jpeg, limitBytes: 10) }
        #expect(throws: PortraitImagingError.unreadable) { try fitDrawing(Data([1, 2, 3])) }
    }
}
