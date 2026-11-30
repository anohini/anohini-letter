import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers
@testable import FamilyCore

/// The face photo the family takes or chooses: upright, no metadata, 768 px, within 300,000
/// base64 characters.
@Suite("Face photo")
struct FacePhotoTests {

    /// A `width` x `height` camera-like JPEG of noise (hard to compress), with an EXIF
    /// orientation, a GPS location and a capture date.
    private func cameraJPEG(width: Int, height: Int, orientation: Int) throws -> Data {
        let context = try #require(CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        var generator = SystemRandomNumberGenerator()
        for y in stride(from: 0, to: height, by: 4) {
            for x in stride(from: 0, to: width, by: 4) {
                context.setFillColor(
                    red: .random(in: 0...1, using: &generator), green: .random(in: 0...1, using: &generator),
                    blue: .random(in: 0...1, using: &generator), alpha: 1
                )
                context.fill(CGRect(x: x, y: y, width: 4, height: 4))
            }
        }
        let image = try #require(context.makeImage())
        let output = NSMutableData()
        let destination = try #require(CGImageDestinationCreateWithData(output as CFMutableData, UTType.jpeg.identifier as CFString, 1, nil))
        let properties: [CFString: Any] = [
            kCGImagePropertyOrientation: orientation,
            kCGImageDestinationLossyCompressionQuality: 1.0,
            kCGImagePropertyGPSDictionary: [kCGImagePropertyGPSLatitude: 35.68, kCGImagePropertyGPSLongitude: 139.76],
            kCGImagePropertyExifDictionary: [kCGImagePropertyExifDateTimeOriginal: "2026:11:30 10:00:00"]
        ]
        CGImageDestinationAddImage(destination, image, properties as CFDictionary)
        #expect(CGImageDestinationFinalize(destination))
        return output as Data
    }

    private func properties(_ jpeg: Data) throws -> [CFString: Any] {
        let source = try #require(CGImageSourceCreateWithData(jpeg as CFData, nil))
        return try #require(CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any])
    }

    @Test("the limits match the rules")
    func limits() {
        #expect(maxFaceBase64Chars == 300_000)
        #expect(maxFaceJpegBytes == 225_000)
        #expect(base64Length(maxFaceJpegBytes) == maxFaceBase64Chars)
        #expect(faceEdgePx == 768)
    }

    @Test("a large camera photo becomes upright, 768 on the long edge, without metadata, within the field")
    func cameraPhoto() async throws {
        let input = try cameraJPEG(width: 2400, height: 1800, orientation: 6)
        #expect(try properties(input)[kCGImagePropertyGPSDictionary] != nil)
        let prepared = await prepareFacePhoto(PickedPhoto(load: { input }))
        guard case let .ready(encoded) = prepared else {
            Issue.record("not prepared: \(prepared)")
            return
        }
        // Orientation 6 stands the landscape shot up.
        #expect(encoded.width == 576)
        #expect(encoded.height == 768)
        #expect(base64Length(encoded.jpeg.count) <= maxFaceBase64Chars)
        #expect(isStorableFace(encoded.jpeg))
        let output = try properties(encoded.jpeg)
        #expect(output[kCGImagePropertyGPSDictionary] == nil)
        let exif = output[kCGImagePropertyExifDictionary] as? [CFString: Any]
        #expect(exif?[kCGImagePropertyExifDateTimeOriginal] == nil)
        #expect((output[kCGImagePropertyOrientation] as? Int ?? 1) == 1)
    }

    @Test("a photo that cannot be read is said so, and nothing is kept")
    func unreadable() async {
        #expect(await prepareFacePhoto(PickedPhoto(load: { Data("not an image".utf8) })) == .failed(.unreadable))
        #expect(await prepareFacePhoto(PickedPhoto(load: { throw PictureTestError() })) == .failed(.unreadable))
    }

    @Test("only a JPEG within 300,000 base64 characters can be stored")
    func storable() {
        #expect(isStorableFace(fakeJpeg(1)))
        #expect(isStorableFace(Data([0xFF, 0xD8]) + Data(repeating: 1, count: maxFaceJpegBytes - 2)))
        #expect(!isStorableFace(Data([0xFF, 0xD8]) + Data(repeating: 1, count: maxFaceJpegBytes)))
        #expect(!isStorableFace(Data("not a jpeg".utf8)))
        #expect(!isStorableFace(Data()))
    }
}
