import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `PictureMappingTest`, plus the exact write keys.
@Suite("Picture mapping")
struct PictureMappingTests {

    private let jpeg = Data([0xFF, 0xD8, 0xFF, 0xE0, 0, 16])
    private var image: String { encodePictureBase64(jpeg) }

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
        #expect(Portrait(personId: "p", jpeg: Data(jpeg), model: "m") == Portrait(personId: "p", jpeg: jpeg, model: "m"))
        let day = LocalDay(year: 2026, month: 11, day: 28)!
        #expect(Illustration(day: day, jpeg: Data(jpeg), model: "m") == Illustration(day: day, jpeg: jpeg, model: "m"))
    }
}
