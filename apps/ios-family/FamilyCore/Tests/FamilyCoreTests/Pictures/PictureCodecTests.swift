import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers
@testable import FamilyCore

/// `fitDrawing` on real ImageIO images, as the model's PNG or JPEG would arrive.
@Suite("Picture codec")
struct PictureCodecTests {

    /// A noisy image, so the JPEG is not trivially small.
    private func drawing(width: Int, height: Int) -> CGImage {
        let context = CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        )!
        var seed: UInt64 = 42
        for y in stride(from: 0, to: height, by: 8) {
            for x in stride(from: 0, to: width, by: 8) {
                seed = seed &* 6_364_136_223_846_793_005 &+ 1
                let shade = CGFloat(seed >> 56) / 255
                context.setFillColor(CGColor(red: shade, green: 1 - shade, blue: CGFloat(x % 255) / 255, alpha: 1))
                context.fill(CGRect(x: x, y: y, width: 8, height: 8))
            }
        }
        return context.makeImage()!
    }

    private func encoded(_ image: CGImage, as type: UTType, properties: [CFString: Any] = [:]) -> Data {
        let output = NSMutableData()
        let destination = CGImageDestinationCreateWithData(output as CFMutableData, type.identifier as CFString, 1, nil)!
        CGImageDestinationAddImage(destination, image, properties as CFDictionary)
        #expect(CGImageDestinationFinalize(destination))
        return output as Data
    }

    private func size(of jpeg: Data) -> (width: Int, height: Int)? {
        guard let source = CGImageSourceCreateWithData(jpeg as CFData, nil), let image = CGImageSourceCreateImageAtIndex(source, 0, nil) else {
            return nil
        }
        return (image.width, image.height)
    }

    private func properties(of jpeg: Data) -> [CFString: Any] {
        guard let source = CGImageSourceCreateWithData(jpeg as CFData, nil) else { return [:] }
        return CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any] ?? [:]
    }

    @Test("a large PNG drawing becomes a JPEG at the scene edge, within the field")
    func scenePng() throws {
        let png = encoded(drawing(width: 1184, height: 888), as: .png)
        let jpeg = try fitDrawing(png, maxEdge: sceneEdgePx)
        #expect(isJpeg(jpeg))
        #expect(jpeg.count <= maxPictureJpegBytes)
        #expect(base64Length(jpeg.count) <= maxPictureBase64Chars)
        let fitted = size(of: jpeg)
        #expect(fitted?.width == 1024)
        #expect(fitted?.height == 768)
    }

    @Test("a small drawing is never enlarged")
    func neverEnlarged() throws {
        let jpeg = try fitDrawing(encoded(drawing(width: 300, height: 300), as: .png), maxEdge: characterEdgePx)
        #expect(size(of: jpeg)?.width == 300)
    }

    @Test("the stored JPEG carries no metadata")
    func noMetadata() throws {
        let tagged = encoded(drawing(width: 400, height: 300), as: .jpeg, properties: [
            kCGImagePropertyExifDictionary: [kCGImagePropertyExifUserComment: "secret"],
            kCGImagePropertyTIFFDictionary: [kCGImagePropertyTIFFMake: "Camera"],
            kCGImagePropertyGPSDictionary: [
                kCGImagePropertyGPSLatitude: 35.0, kCGImagePropertyGPSLatitudeRef: "N",
                kCGImagePropertyGPSLongitude: 139.0, kCGImagePropertyGPSLongitudeRef: "E"
            ]
        ])
        let before = properties(of: tagged)
        #expect((before[kCGImagePropertyTIFFDictionary] as? [CFString: Any])?[kCGImagePropertyTIFFMake] != nil)
        #expect(before[kCGImagePropertyGPSDictionary] != nil)
        let stored = properties(of: try fitDrawing(tagged, maxEdge: sceneEdgePx))
        #expect(stored[kCGImagePropertyGPSDictionary] == nil)
        #expect((stored[kCGImagePropertyTIFFDictionary] as? [CFString: Any])?[kCGImagePropertyTIFFMake] == nil)
        #expect((stored[kCGImagePropertyExifDictionary] as? [CFString: Any])?[kCGImagePropertyExifUserComment] == nil)
    }

    @Test("a rotated drawing is stored upright")
    func upright() throws {
        let rotated = encoded(drawing(width: 200, height: 100), as: .jpeg, properties: [kCGImagePropertyOrientation: 6])
        let fitted = size(of: try fitDrawing(rotated, maxEdge: sceneEdgePx))
        #expect(fitted?.width == 100)
        #expect(fitted?.height == 200)
    }

    @Test("a drawing that cannot fit even small is too large")
    func tooLarge() {
        let png = encoded(drawing(width: 800, height: 600), as: .png)
        #expect(throws: PictureCodecError.tooLarge) { try fitDrawing(png, maxEdge: sceneEdgePx, limitBytes: 100) }
    }

    @Test("bytes that are not an image are unreadable")
    func unreadable() {
        #expect(throws: PictureCodecError.unreadable) { try fitDrawing(Data("not an image".utf8), maxEdge: sceneEdgePx) }
        #expect(throws: PictureCodecError.unreadable) { try fitDrawing(Data(), maxEdge: sceneEdgePx) }
    }
}
