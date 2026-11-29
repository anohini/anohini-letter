import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `PictureSizingTest`.
@Suite("Picture sizing")
struct PictureSizingTests {

    @Test("base64 length is four characters per three bytes, padded")
    func base64Lengths() {
        #expect(base64Length(0) == 0)
        #expect(base64Length(1) == 4)
        #expect(base64Length(3) == 4)
        #expect(base64Length(4) == 8)
        #expect(base64Length(675_000) == 900_000)
    }

    @Test("the byte limit is the largest JPEG whose base64 fits the rules")
    func byteLimit() {
        #expect(maxPictureJpegBytes == 675_000)
        #expect(base64Length(maxPictureJpegBytes) <= maxPictureBase64Chars)
        #expect(base64Length(maxPictureJpegBytes + 1) > maxPictureBase64Chars)
        #expect(Data(count: maxPictureJpegBytes).base64EncodedString().count == maxPictureBase64Chars)
    }

    @Test("sizes to try shrink from the long edge, never grow, and never repeat")
    func sizes() {
        #expect(pictureSizes(width: 1184, height: 888, maxEdge: 1024) == [
            PixelSize(width: 1024, height: 768), PixelSize(width: 768, height: 576), PixelSize(width: 512, height: 384)
        ])
        #expect(pictureSizes(width: 600, height: 600, maxEdge: 768) == [
            PixelSize(width: 600, height: 600), PixelSize(width: 576, height: 576), PixelSize(width: 384, height: 384)
        ])
        // 128 and 96 both leave an 80 px image as it is: tried once.
        #expect(pictureSizes(width: 80, height: 80, maxEdge: 128) == [PixelSize(width: 80, height: 80), PixelSize(width: 64, height: 64)])
    }

    @Test("the first size and quality that fits is kept")
    func firstFit() {
        var tried: [(PixelSize, Int)] = []
        let jpeg = fitPictureJpeg(width: 1024, height: 1024, maxEdge: 1024, limitBytes: 100) { size, quality in
            tried.append((size, quality))
            return [UInt8](repeating: 0, count: size.width <= 768 && quality <= 75 ? 90 : 200)
        }
        #expect(jpeg?.count == 90)
        #expect(tried.first?.0 == PixelSize(width: 1024, height: 1024))
        #expect(tried.first?.1 == 85)
        #expect(tried.last?.0 == PixelSize(width: 768, height: 768))
        #expect(tried.last?.1 == 75)
    }

    @Test("nothing fits even at the smallest size and lowest quality")
    func nothingFits() {
        var tries = 0
        let jpeg = fitPictureJpeg(width: 1024, height: 1024, maxEdge: 1024, limitBytes: 10) { _, _ in
            tries += 1
            return [UInt8](repeating: 0, count: 11)
        }
        #expect(jpeg == nil)
        // Three sizes at five qualities each.
        #expect(tries == 15)
    }

    @Test("an encoder failure ends the fitting with that error")
    func encoderFailure() {
        #expect(throws: PictureCodecError.unreadable) {
            try fitPictureJpeg(width: 100, height: 100, maxEdge: 100) { _, _ in throw PictureCodecError.unreadable }
        }
    }

    @Test("base64 round trips, and broken text is no image")
    func roundTrip() {
        let bytes = Data([0xFF, 0xD8, 0xFF, 0, 1, 2, 3])
        let text = encodePictureBase64(bytes)
        #expect(!text.contains("\n"))
        #expect(decodePictureBase64(text) == bytes)
        #expect(decodePictureBase64("not base64 !!") == nil)
        #expect(decodePictureBase64("") == nil)
        #expect(decodePictureBase64(42) == nil)
        #expect(decodePictureBase64(nil) == nil)
    }

    @Test("only a JPEG is an image")
    func onlyJpeg() {
        #expect(decodePictureBase64(encodePictureBase64(Data([0x89, 0x50, 0x4E, 0x47]))) == nil)
        #expect(decodePictureBase64(encodePictureBase64(Data([0xFF, 0xD8]))) == nil)
    }

    @Test("too long stored text is no image")
    func tooLong() {
        #expect(decodePictureBase64(String(repeating: "A", count: maxPictureBase64Chars + 4)) == nil)
    }
}
