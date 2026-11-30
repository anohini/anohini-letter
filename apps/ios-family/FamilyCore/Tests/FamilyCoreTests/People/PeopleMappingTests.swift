import Foundation
import Testing
@testable import FamilyCore

/// `people/{id}` and `portraits/{id}`: read strictly, written with exactly the rules' keys.
@Suite("People mapping")
struct PeopleMappingTests {

    private let jpeg = Data([0xFF, 0xD8, 0xFF, 0xE0, 0, 16])
    private var face: String { encodePictureBase64(jpeg) }
    private let addedAt = Date(timeIntervalSince1970: 1_764_366_000)

    private var person: [String: Any] {
        ["name": "Ken", "face": face, "addedAt": addedAt, "addedBy": "uid-kiosk", "consent": true]
    }

    private var portrait: [String: Any] {
        ["image": face, "createdAt": addedAt, "createdBy": "uid-1", "model": "gemini-2.5-flash-image"]
    }

    private func with(_ data: [String: Any], _ key: String, _ value: Any) -> [String: Any] {
        data.merging([key: value]) { _, new in new }
    }

    private func without(_ data: [String: Any], _ key: String) -> [String: Any] {
        data.filter { $0.key != key }
    }

    @Test("a person with consent is read with their face, adder and time")
    func personRead() {
        let read = personOrNil(id: "p1", data: person)
        #expect(read == Person(id: "p1", name: "Ken", face: jpeg, addedBy: "uid-kiosk", addedAtMillis: 1_764_366_000_000))
    }

    @Test("a person whose server time is still pending is read too")
    func pending() {
        #expect(personOrNil(id: "p1", data: with(person, "addedAt", NSNull()))?.addedAtMillis == nil)
        #expect(personOrNil(id: "p1", data: without(person, "addedAt"))?.name == "Ken")
    }

    @Test("no consent, no name or no readable face is no person")
    func notAPerson() {
        #expect(personOrNil(id: "p1", data: without(person, "consent")) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "consent", false)) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "consent", "true")) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "consent", NSNumber(value: 1))) == nil)
        #expect(personOrNil(id: "p1", data: without(person, "name")) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "name", "   ")) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "name", "Ken\nHana")) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "name", String(repeating: "a", count: 21))) == nil)
        #expect(personOrNil(id: "p1", data: without(person, "face")) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "face", "???")) == nil)
        #expect(personOrNil(id: "p1", data: with(person, "face", encodePictureBase64(Data("not a jpeg".utf8)))) == nil)
        #expect(personOrNil(id: "", data: person) == nil)
    }

    @Test("a face longer than the rules' 300,000 characters is not read")
    func faceTooLong() {
        let long = Data([0xFF, 0xD8]) + Data(repeating: 1, count: maxFaceJpegBytes)
        #expect(base64Length(long.count) > maxFaceBase64Chars)
        #expect(personOrNil(id: "p1", data: with(person, "face", encodePictureBase64(long))) == nil)
    }

    @Test("the name is read as the kiosk wrote it, trimmed")
    func nameAsWritten() {
        #expect(personOrNil(id: "p1", data: with(person, "name", " Grandma Teruko "))?.name == "Grandma Teruko")
    }

    @Test("a missing adder is read as unknown")
    func missingAdder() {
        #expect(personOrNil(id: "p1", data: without(person, "addedBy"))?.addedBy == "")
    }

    @Test("a portrait is read with its model; a missing model is unknown")
    func portraitRead() {
        #expect(portraitOrNil(id: "p1", data: portrait) == Portrait(personId: "p1", jpeg: jpeg, model: "gemini-2.5-flash-image"))
        #expect(portraitOrNil(id: "p1", data: without(portrait, "model"))?.model == "")
    }

    @Test("a portrait without a readable JPEG is no portrait")
    func notAPortrait() {
        #expect(portraitOrNil(id: "p1", data: without(portrait, "image")) == nil)
        #expect(portraitOrNil(id: "p1", data: with(portrait, "image", "???")) == nil)
        #expect(portraitOrNil(id: "", data: portrait) == nil)
    }

    @Test("the person write carries exactly the rules' keys, with consent")
    func personWrite() {
        let doc = personDocument(name: "Ken", face: jpeg, uid: "uid-me", serverTime: "SERVER")
        #expect(Set(doc.keys) == ["name", "face", "addedAt", "addedBy", "consent"])
        #expect(doc["name"] as? String == "Ken")
        #expect(doc["face"] as? String == face)
        #expect(doc["addedAt"] as? String == "SERVER")
        #expect(doc["addedBy"] as? String == "uid-me")
        #expect(doc["consent"] as? Bool == true)
        #expect(personOrNil(id: "p1", data: with(doc, "addedAt", addedAt))?.face == jpeg)
    }

    @Test("the portrait write carries exactly the rules' keys")
    func portraitWrite() {
        let drawn = Portrait(personId: "p1", jpeg: jpeg, model: "gemini-2.5-flash-image")
        let doc = portraitDocument(drawn, uid: "uid-me", serverTime: "SERVER")
        #expect(Set(doc.keys) == ["image", "createdAt", "createdBy", "model"])
        #expect(doc["createdBy"] as? String == "uid-me")
        #expect(doc["createdAt"] as? String == "SERVER")
        #expect(portraitOrNil(id: "p1", data: doc) == drawn)
    }

    @Test("the paths are the rules' collections")
    func paths() {
        #expect(FirestorePaths.people == "people")
        #expect(FirestorePaths.portraits == "portraits")
        #expect(FirestorePaths.kioskUid == "kioskUid")
    }
}
