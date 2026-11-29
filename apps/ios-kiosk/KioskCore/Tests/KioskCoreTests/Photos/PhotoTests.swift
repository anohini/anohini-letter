import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers
@testable import KioskCore

/// A solid JPEG of the given size, made in memory.
func makeJPEG(width: Int, height: Int) -> Data {
    let context = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
        space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
    )!
    context.setFillColor(CGColor(red: 0.8, green: 0.6, blue: 0.4, alpha: 1))
    context.fill(CGRect(x: 0, y: 0, width: width, height: height))
    let data = NSMutableData()
    let destination = CGImageDestinationCreateWithData(data, UTType.jpeg.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(destination, context.makeImage()!, nil)
    CGImageDestinationFinalize(destination)
    return data as Data
}

private func photo(_ id: String, note: String? = nil, from: String? = nil) -> HomePhoto {
    HomePhoto(id: id, jpeg: Data([1]), width: 4, height: 3, addedAtMillis: 0, note: note, from: from)
}

@Suite("Photos")
struct PhotoTests {

    @Test("a photo's words are read trimmed; missing, blank or non-text words are none")
    func words() {
        #expect(photoText("  We won on Sunday! ") == "We won on Sunday!")
        #expect(photoText(nil) == nil)
        #expect(photoText("   ") == nil)
        #expect(photoText(42) == nil)
        #expect(photoText(["We", "won"]) == nil)
        #expect(photo("p").note == nil && photo("p").from == nil)
    }

    @Test("photos are equal by id, time, size and words, not by comparing bytes")
    func equality() {
        let a = HomePhoto(id: "p", jpeg: Data([1, 2]), width: 4, height: 3, addedAtMillis: 5)
        #expect(a == HomePhoto(id: "p", jpeg: Data([3, 4]), width: 4, height: 3, addedAtMillis: 5))
        #expect(a != HomePhoto(id: "q", jpeg: Data([1, 2]), width: 4, height: 3, addedAtMillis: 5))
        #expect(a != HomePhoto(id: "p", jpeg: Data([1, 2]), width: 4, height: 3, addedAtMillis: 5, note: "hi"))
    }

    @Test("sample size: powers of two while both edges still cover the target")
    func sampling() {
        #expect(sampleSize(srcWidth: 1280, srcHeight: 960, reqWidth: 2856, reqHeight: 1280) == 1)
        #expect(sampleSize(srcWidth: 4000, srcHeight: 3000, reqWidth: 1920, reqHeight: 1080) == 2)
        #expect(sampleSize(srcWidth: 8000, srcHeight: 6000, reqWidth: 1920, reqHeight: 1080) == 4)
        #expect(sampleSize(srcWidth: 3000, srcHeight: 2000, reqWidth: 1920, reqHeight: 1080) == 1)
        #expect(sampleSize(srcWidth: 0, srcHeight: 0, reqWidth: 1920, reqHeight: 1080) == 1)
        #expect(sampleSize(srcWidth: 4000, srcHeight: 3000, reqWidth: 0, reqHeight: 0) == 1)
    }

    @Test("decoding reads the size and downsamples like Android")
    func decoding() throws {
        let jpeg = makeJPEG(width: 1280, height: 960)
        #expect(imagePixelSize(jpeg) == PixelSize(width: 1280, height: 960))
        let wall = try #require(decodeSampled(jpeg, reqWidth: 512, reqHeight: 400))
        #expect(wall.width == 640 && wall.height == 480)
        let whole = try #require(decodeSampled(jpeg, reqWidth: 1_024, reqHeight: 1_024))
        #expect(whole.width == 1280)
        #expect(decodeSampled(Data([1, 2, 3]), reqWidth: 10, reqHeight: 10) == nil)
        #expect(imagePixelSize(Data()) == nil)
    }

    @Test("decoding for a frame samples for the fit")
    func decodingForFrame() throws {
        let jpeg = makeJPEG(width: 1280, height: 960)
        // Fit: drawn at 300 x 225, so sampled by 4 (320 x 240).
        let fitted = try #require(decodeForFrame(jpeg, frameWidth: 300, frameHeight: 600))
        #expect(fitted.width == 320 && fitted.height == 240)
        // Crop: must cover 640 x 480, so sampled by 2.
        let cropped = try #require(decodeForFrame(jpeg, frameWidth: 640, frameHeight: 480))
        #expect(cropped.width == 640)
    }

    @Test("photo fit and decode target size")
    func fit() {
        #expect(photoFit(photoWidth: 1080, photoHeight: 1920, frameWidth: 1080, frameHeight: 2400) == .crop)
        #expect(photoFit(photoWidth: 1920, photoHeight: 1080, frameWidth: 1080, frameHeight: 2400) == .fitWithBackdrop)
        #expect(photoFit(photoWidth: 0, photoHeight: 0, frameWidth: 1, frameHeight: 1) == .crop)
        #expect(decodeTargetSize(photoWidth: 1920, photoHeight: 1080, frameWidth: 1080, frameHeight: 2400, fit: .fitWithBackdrop) == PixelSize(width: 1080, height: 608))
        #expect(decodeTargetSize(photoWidth: 1920, photoHeight: 1080, frameWidth: 1080, frameHeight: 2400, fit: .crop) == PixelSize(width: 1080, height: 2400))
    }

    @Test("slideshow: next photo wraps, a new photo shows at once, a removed one falls back")
    func slideshow() {
        #expect(nextPhotoId(["a", "b", "c"], after: "a") == "b")
        #expect(nextPhotoId(["a", "b", "c"], after: "c") == "a")
        #expect(nextPhotoId(["a", "b"], after: "gone") == "a")
        #expect(nextPhotoId([], after: "a") == nil)
        #expect(photoAfterListChange(previousIds: [], newIds: ["a", "b"], currentId: nil) == "a")
        #expect(photoAfterListChange(previousIds: ["a", "b"], newIds: ["new", "a", "b"], currentId: "b") == "new")
        #expect(photoAfterListChange(previousIds: ["a", "b", "c"], newIds: ["a", "b"], currentId: "b") == "b")
        #expect(photoAfterListChange(previousIds: ["a", "b"], newIds: ["a"], currentId: "b") == "a")
        #expect(photoAfterListChange(previousIds: ["a"], newIds: [], currentId: "a") == nil)
    }

    @Test("bounded cache: least recently used is evicted; retainOnly drops the rest")
    func cache() {
        let cache = BoundedCache<String>(maxEntries: 2)
        cache.put("a", "A")
        #expect(cache.get("a") == "A")
        #expect(cache.get("b") == nil)
        cache.put("b", "B")
        _ = cache.get("a")
        cache.put("c", "C")
        #expect(cache.keys() == ["a", "c"])
        cache.retainOnly(["c"])
        #expect(cache.keys() == ["c"])
    }
}

@Suite("Family words on the wall")
struct FamilyWordsTests {
    private let haruto = KioskMessage(from: "Haruto", text: "We won on Sunday!")
    private let mika = KioskMessage(from: nil, text: "See you on Saturday.")
    private let ids = ["p2", "p1", "p3"]
    private var notes: [String: KioskMessage] { ["p1": haruto, "p2": mika] }

    @Test("each photo's note is its words, with the name only if given")
    func notesFromPhotos() {
        let photos = [photo("p1", note: "We won on Sunday!", from: "Haruto"), photo("p2", note: "See you on Saturday."), photo("p3")]
        #expect(wallNotes(photos: photos, wallIds: ids, sample: nil) == notes)
    }

    @Test("a sample is the note of every wall picture without words of its own")
    func sample() {
        let notes = wallNotes(photos: [photo("p1", note: "Own words")], wallIds: ["p1", "p9"], sample: sampleFamilyMessage)
        #expect(notes["p1"] == KioskMessage(from: nil, text: "Own words"))
        #expect(notes["p9"] == sampleFamilyMessage)
    }

    @Test("the words of the hung photo show by day only, and go when it is withdrawn")
    func words() {
        #expect(wallWords(hungPhotoId: "p1", isNight: false, wallIds: ids, notes: notes) == haruto)
        #expect(wallWords(hungPhotoId: "p1", isNight: true, wallIds: ids, notes: notes) == nil)
        #expect(wallWords(hungPhotoId: nil, isNight: false, wallIds: ids, notes: notes) == nil)
        #expect(wallWords(hungPhotoId: "p3", isNight: false, wallIds: ids, notes: notes) == nil)
        #expect(wallWords(hungPhotoId: "p1", isNight: false, wallIds: ["p2"], notes: notes) == nil)
        #expect(wallWords(hungPhotoId: "p1", isNight: false, wallIds: [], notes: notes) == nil)
    }
}
