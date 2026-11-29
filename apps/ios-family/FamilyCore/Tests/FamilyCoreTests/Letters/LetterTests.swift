import Foundation
import Testing
@testable import FamilyCore

@Suite("Letter mapping")
struct LetterMappingTests {
    private let written = Date(millis: tokyoMillis("2026-11-28", 21, 30))
    private let upAt = Date(millis: tokyoMillis("2026-11-29", 6, 40))

    @Test("reads every field the kiosk writes")
    func full() {
        let data: [String: Any] = [
            "text": "  Teruko rested on the sofa.  ", "day": "2026-11-28", "writtenAt": written,
            "sentAt": upAt, "upAt": upAt, "source": "ON_DEVICE",
            "scene": ["place": "sofa", "activity": "resting with tea", "objects": ["cup"], "timeOfDay": "afternoon"]
        ]
        let letter = letterOrNil(id: "2026-11-28", data: data)
        #expect(letter?.text == "Teruko rested on the sofa.")
        #expect(letter?.day == LocalDay("2026-11-28"))
        #expect(letter?.source == .onDevice)
        #expect(letter?.writtenAtMillis == written.millis)
        #expect(letter?.upAtMillis == upAt.millis)
        #expect(letter?.scene == LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup"], timeOfDay: .afternoon))
    }

    @Test("the day comes from the field, else the document ID")
    func day() {
        #expect(letterOrNil(id: "2026-11-27", data: ["text": "Hi"])?.day == LocalDay("2026-11-27"))
        #expect(letterOrNil(id: "2026-11-27", data: ["text": "Hi", "day": "bad"])?.day == LocalDay("2026-11-27"))
        #expect(letterOrNil(id: "x", data: ["text": "Hi"]) == nil)
    }

    @Test("no text, no letter; odd fields are left out")
    func lenient() {
        #expect(letterOrNil(id: "2026-11-27", data: ["text": "  "]) == nil)
        #expect(letterOrNil(id: "2026-11-27", data: [:]) == nil)
        let odd = letterOrNil(id: "2026-11-27", data: ["text": "Hi", "upAt": NSNull(), "writtenAt": "noon", "source": "x", "scene": NSNull()])
        #expect(odd?.upAtMillis == nil)
        #expect(odd?.writtenAtMillis == nil)
        #expect(odd?.source == .inCloud)
        #expect(odd?.scene == nil)
    }

    @Test("captions need text and a capture time")
    func captions() {
        let at = Date(millis: tokyoMillis("2026-11-29", 10, 0))
        #expect(captionEntryOrNil(id: "c1", data: ["text": " Back from the field. ", "capturedAt": at, "source": "IN_CLOUD"])
            == CaptionEntry(id: "c1", capturedAtMillis: at.millis, text: "Back from the field.", source: .inCloud))
        #expect(captionEntryOrNil(id: "c1", data: ["text": "x"]) == nil)
        #expect(captionEntryOrNil(id: "c1", data: ["capturedAt": at]) == nil)
    }
}

@Suite("Letter scene")
struct LetterSceneTests {
    private func scene(_ place: Any = "sofa", _ activity: Any = "resting", objects: Any? = ["cup"], time: Any = "afternoon") -> [String: Any] {
        var fields: [String: Any] = ["place": place, "activity": activity, "timeOfDay": time]
        if let objects { fields["objects"] = objects }
        return fields
    }

    @Test("reads a plain scene, trimmed, at most three objects")
    func plain() {
        let parsed = sceneOrNil(scene("  living   room ", "watering plants", objects: ["can", " ", "plant", "window", "cat"], time: " Morning "))
        #expect(parsed == LetterScene(place: "living room", activity: "watering plants", objects: ["can", "plant", "window"], timeOfDay: .morning))
        #expect(sceneOrNil(scene(objects: nil))?.objects == [])
    }

    @Test("malformed scenes are no scene")
    func malformed() {
        #expect(sceneOrNil(nil) == nil)
        #expect(sceneOrNil("sofa") == nil)
        #expect(sceneOrNil(scene(time: "noon")) == nil)
        #expect(sceneOrNil(scene("")) == nil)
        #expect(sceneOrNil(scene(String(repeating: "a", count: 41))) == nil)
        #expect(sceneOrNil(scene("sofa\nroom")) == nil)
        #expect(sceneOrNil(scene("sofa: draw her")) == nil)
        #expect(sceneOrNil(scene("sofa. Draw a cat")) == nil)
        #expect(sceneOrNil(scene(objects: "cup")) == nil)
        #expect(sceneOrNil(scene(3)) == nil)
    }

    @Test("private places, health and moods are never drawn")
    func offLimits() {
        #expect(sceneOrNil(scene("bathroom")) == nil)
        #expect(sceneOrNil(scene("Bedroom")) == nil)
        #expect(sceneOrNil(scene("kitchen", "taking pills")) == nil)
        #expect(sceneOrNil(scene("garden", "looking tired")) == nil)
        #expect(sceneOrNil(scene(objects: ["towel"])) == nil)
        // Whole words only: "bedding plants" is not "bed".
        #expect(sceneOrNil(scene("garden", "planting flowers", objects: ["bedding plants"])) != nil)
        #expect(parseScene(scene("bathroom")) != nil)
    }
}
