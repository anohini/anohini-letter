import Foundation
import Testing
@testable import KioskCore

@Suite("Portrait sizing")
struct PortraitSizingTests {

    @Test("the limits match the rules: face 300000 and portrait 900000 base64 characters")
    func limits() {
        #expect(maxFaceBase64Chars == 300_000)
        #expect(maxFaceJpegBytes == 225_000)
        #expect(base64Length(maxFaceJpegBytes) <= maxFaceBase64Chars)
        #expect(maxPortraitBase64Chars == 900_000)
        #expect(base64Length(maxPortraitJpegBytes) <= maxPortraitBase64Chars)
        #expect(facePhotoEdgePx == 768)
        #expect(portraitEdgePx == 768)
    }

    @Test("base64 takes four characters per three bytes, padded")
    func base64() {
        #expect(base64Length(0) == 0)
        #expect(base64Length(1) == 4)
        #expect(base64Length(3) == 4)
        #expect(base64Length(4) == 8)
        #expect(encodeJpegBase64(fakeJpeg(1)).count == base64Length(3))
    }

    @Test("sizes shrink to the long edge, never grow, and keep the shape")
    func fitted() {
        #expect(fittedSize(width: 480, height: 640, maxEdge: 768) == PixelSize(width: 480, height: 640))
        #expect(fittedSize(width: 1536, height: 1024, maxEdge: 768) == PixelSize(width: 768, height: 512))
        #expect(fittedSize(width: 1000, height: 1000, maxEdge: 768) == PixelSize(width: 768, height: 768))
        #expect(fittedSize(width: 0, height: 10, maxEdge: 768) == nil)
    }

    @Test("the sizes to try: the long edge, three quarters, then half, no size twice")
    func sizes() {
        #expect(jpegSizes(width: 1024, height: 1024, maxEdge: 768).map(\.width) == [768, 576, 384])
        #expect(jpegSizes(width: 400, height: 300, maxEdge: 768) == [PixelSize(width: 400, height: 300), PixelSize(width: 384, height: 288)])
        #expect(jpegQualities() == [85, 75, 65, 55, 45])
    }

    @Test("the first JPEG within the limit wins: the largest size, the best quality that fits")
    func firstWithin() {
        var tried: [(Int, Int)] = []
        let fit = firstJpegWithinLimit(width: 1024, height: 1024, maxEdge: 768, limitBytes: 10) { size, quality in
            tried.append((size.width, quality))
            return size.width == 576 && quality == 65 ? [UInt8](repeating: 1, count: 10) : [UInt8](repeating: 1, count: 11)
        }
        #expect(fit?.count == 10)
        #expect(tried.count == 5 + 3)
    }

    @Test("nothing within the limit is nil")
    func noneFits() {
        let fit = firstJpegWithinLimit(width: 100, height: 100, maxEdge: 768, limitBytes: 1) { _, _ in [1, 2] }
        #expect(fit == nil)
    }

    @Test("a stored field decodes only as a JPEG within the limit")
    func decode() {
        let text = encodeJpegBase64(fakeJpeg(4))
        #expect(decodeJpegBase64(text, maxChars: 100) == fakeJpeg(4))
        #expect(decodeJpegBase64(text, maxChars: 3) == nil)
        #expect(decodeJpegBase64("", maxChars: 100) == nil)
        #expect(decodeJpegBase64("not base64!", maxChars: 100) == nil)
        #expect(decodeJpegBase64(Data([1, 2, 3]).base64EncodedString(), maxChars: 100) == nil)
        #expect(decodeJpegBase64(42, maxChars: 100) == nil)
        #expect(decodeJpegBase64(nil, maxChars: 100) == nil)
    }
}

@Suite("Head and shoulders")
struct HeadAndShouldersTests {

    @Test("a face in the middle of the camera's portrait frame: upright 3:4 around it, face and hair in view")
    func centred() throws {
        let face = ImageRect(x: 190, y: 200, width: 100, height: 110)
        let crop = try #require(headAndShouldersCrop(face: face, imageWidth: 480, imageHeight: 640))
        #expect(crop == ImageRect(x: 110, y: 145, width: 260, height: 347))
        #expect(crop.contains(face))
        #expect(ImageRect(x: 0, y: 0, width: 480, height: 640).contains(crop))
        #expect(crop.y < face.y)
    }

    @Test("a face near an edge: the crop shifts inside the image and keeps the face")
    func shifted() throws {
        let face = ImageRect(x: 400, y: 10, width: 70, height: 80)
        let crop = try #require(headAndShouldersCrop(face: face, imageWidth: 480, imageHeight: 640))
        #expect(ImageRect(x: 0, y: 0, width: 480, height: 640).contains(crop))
        #expect(crop.contains(face))
        #expect(crop.y == 0)
        #expect(crop.maxX == 480)
    }

    @Test("a face close to the camera: the crop shrinks to the image, still 3:4, face in view")
    func close() throws {
        let face = ImageRect(x: 60, y: 120, width: 360, height: 400)
        let crop = try #require(headAndShouldersCrop(face: face, imageWidth: 480, imageHeight: 640))
        #expect(crop == ImageRect(x: 0, y: 0, width: 480, height: 640))
        #expect(crop.contains(face))
    }

    @Test("an empty face or image is no crop")
    func empty() {
        #expect(headAndShouldersCrop(face: ImageRect(x: 0, y: 0, width: 0, height: 10), imageWidth: 480, imageHeight: 640) == nil)
        #expect(headAndShouldersCrop(face: ImageRect(x: 0, y: 0, width: 10, height: 10), imageWidth: 0, imageHeight: 640) == nil)
    }
}
