import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `PictureMappingTest`, plus the exact write keys.
@Suite("Picture mapping")
struct PictureMappingTests {

    private let jpeg = Data([0xFF, 0xD8, 0xFF, 0xE0, 0, 16])
    private var image: String { encodePictureBase64(jpeg) }

    private var character: [String: Any] {
        ["image": image, "createdAt": Date(timeIntervalSince1970: 1_764_366_000), "createdBy": "uid-1", "consent": true]
    }

    private var illustration: [String: Any] {
        [
            "image": image,
            "day": "2026-11-28",
            "createdAt": Date(timeIntervalSince1970: 1_764_366_000),
            "createdBy": "uid-1",
            "source": "IN_CLOUD",
            "model": "gemini-2.5-flash-image"
        ]
    }

    private func with(_ data: [String: Any], _ key: String, _ value: Any) -> [String: Any] {
        data.merging([key: value]) { _, new in new }
    }

    private func without(_ data: [String: Any], _ key: String) -> [String: Any] {
        data.filter { $0.key != key }
    }

    @Test("a character with consent is read")
    func characterRead() {
        #expect(characterOrNil(character)?.jpeg == jpeg)
    }

    @Test("a pending character without its server time is read too")
    func pendingCharacter() {
        #expect(characterOrNil(with(character, "createdAt", NSNull()))?.jpeg == jpeg)
        #expect(characterOrNil(without(character, "createdAt"))?.jpeg == jpeg)
    }

    @Test("no consent or no image is no character")
    func noConsent() {
        #expect(characterOrNil(without(character, "consent")) == nil)
        #expect(characterOrNil(with(character, "consent", false)) == nil)
        #expect(characterOrNil(with(character, "consent", "true")) == nil)
        #expect(characterOrNil(with(character, "consent", 1)) == nil)
        #expect(characterOrNil(with(character, "consent", NSNumber(value: 1))) == nil)
        #expect(characterOrNil(without(character, "image")) == nil)
        #expect(characterOrNil(with(character, "image", "???")) == nil)
    }

    @Test("a stored boolean from Firestore (NSNumber) counts as consent")
    func nsNumberBoolean() {
        #expect(characterOrNil(with(character, "consent", NSNumber(value: true)))?.jpeg == jpeg)
    }

    @Test("an illustration is read with its day and model")
    func illustrationRead() {
        let read = illustrationOrNil(id: "2026-11-28", data: illustration)
        #expect(read?.day == LocalDay(year: 2026, month: 11, day: 28))
        #expect(read?.model == "gemini-2.5-flash-image")
        #expect(read?.jpeg == jpeg)
    }

    @Test("the day must match the document id")
    func dayMatchesId() {
        #expect(illustrationOrNil(id: "2026-11-27", data: illustration) == nil)
        #expect(illustrationOrNil(id: "latest", data: with(illustration, "day", "latest")) == nil)
        #expect(illustrationOrNil(id: "2026-11-28", data: without(illustration, "day")) == nil)
        #expect(illustrationOrNil(id: "2026-02-30", data: with(illustration, "day", "2026-02-30")) == nil)
        #expect(illustrationOrNil(id: " 2026-11-28", data: with(illustration, "day", " 2026-11-28")) == nil)
    }

    @Test("only a cloud picture with an image is shown")
    func onlyCloud() {
        #expect(illustrationOrNil(id: "2026-11-28", data: with(illustration, "source", "ON_DEVICE")) == nil)
        #expect(illustrationOrNil(id: "2026-11-28", data: without(illustration, "image")) == nil)
    }

    @Test("a missing model name is shown as unknown")
    func missingModel() {
        #expect(illustrationOrNil(id: "2026-11-28", data: without(illustration, "model"))?.model == "")
    }

    @Test("the character write carries exactly the rules' keys, with consent")
    func characterWrite() {
        let doc = characterDocument(jpeg: jpeg, uid: "uid-1", serverTime: "SERVER")
        #expect(Set(doc.keys) == ["image", "createdAt", "createdBy", "consent"])
        #expect(doc["image"] as? String == image)
        #expect(doc["createdAt"] as? String == "SERVER")
        #expect(doc["createdBy"] as? String == "uid-1")
        #expect(doc["consent"] as? Bool == true)
        #expect(characterOrNil(doc)?.jpeg == jpeg)
    }

    @Test("the illustration write carries exactly the rules' keys, always from the cloud")
    func illustrationWrite() {
        let picture = Illustration(day: LocalDay(year: 2026, month: 11, day: 28)!, jpeg: jpeg, model: "gemini-2.5-flash-image")
        let doc = illustrationDocument(picture, uid: "uid-1", serverTime: "SERVER")
        #expect(Set(doc.keys) == ["image", "day", "createdAt", "createdBy", "source", "model"])
        #expect(doc["source"] as? String == "IN_CLOUD")
        #expect(doc["day"] as? String == "2026-11-28")
        #expect(illustrationOrNil(id: "2026-11-28", data: doc) == picture)
    }

    @Test("pictures compare by their bytes")
    func compareBytes() {
        #expect(CharacterImage(jpeg: Data(jpeg)) == CharacterImage(jpeg: jpeg))
        let day = LocalDay(year: 2026, month: 11, day: 28)!
        #expect(Illustration(day: day, jpeg: Data(jpeg), model: "m") == Illustration(day: day, jpeg: jpeg, model: "m"))
    }
}
