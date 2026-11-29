import Foundation
import Testing
@testable import KioskCore

/// Port of Android's `LetterDocumentTest` (the Firestore types themselves are the app's).
@Suite("LetterDocument")
struct LetterDocumentTests {
    private let letter = DailyLetter(
        day: letterDay,
        text: "Someone seemed to make tea in the morning. The cat came to the veranda again.",
        source: .onDevice,
        writtenAtMillis: 1_764_420_000_250,
        upAtMillis: 1_764_452_400_000
    )

    @Test("the document id is the letter's day, in the letters collection")
    func documentId() {
        #expect(LetterDocument(letter).documentId == "2026-11-29")
        #expect(FirestorePaths.letters == "letters")
    }

    @Test("there are exactly the seven rule-checked fields")
    func fields() {
        #expect(LetterFields.all == ["text", "day", "writtenAt", "sentAt", "upAt", "source", "scene"])
        #expect(Set([SceneFields.place, SceneFields.activity, SceneFields.objects, SceneFields.timeOfDay]) == ["place", "activity", "objects", "timeOfDay"])
    }

    @Test("values are written as the rules expect")
    func values() {
        let document = LetterDocument(letter)
        #expect(document.text == letter.text)
        #expect(document.day == "2026-11-29")
        #expect(document.writtenAt == TimestampParts(seconds: 1_764_420_000, nanoseconds: 250_000_000))
        #expect(document.upAt == TimestampParts(seconds: 1_764_452_400, nanoseconds: 0))
        #expect(document.source == "ON_DEVICE")
    }

    @Test("no morning seen is a nil up time")
    func noMorning() {
        let document = LetterDocument(DailyLetter(day: letterDay, text: "Hi.", source: .inCloud, writtenAtMillis: 1, upAtMillis: nil))
        #expect(document.upAt == nil)
        #expect(document.source == "IN_CLOUD")
    }

    @Test("a long text is cut to the rule limit")
    func longText() {
        let document = LetterDocument(DailyLetter(day: letterDay, text: String(repeating: "x", count: 1_500), source: .onDevice, writtenAtMillis: 1, upAtMillis: nil))
        #expect(document.text.count == maxLetterTextChars)
        #expect(letterTextForUpload(String(repeating: "x", count: 999) + "\u{1F600}") == String(repeating: "x", count: 999))
    }

    @Test("a letter without a scene has none")
    func noScene() {
        #expect(LetterDocument(letter).scene == nil)
        #expect(LetterDocument(letter).sceneMap == nil)
    }

    @Test("the scene is a map of exactly its four fields")
    func sceneMap() throws {
        let scene = LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup", "cushion"], timeOfDay: .afternoon)
        let map = try #require(LetterDocument(letter.with(scene: scene)).sceneMap)
        #expect(Set(map.keys) == ["place", "activity", "objects", "timeOfDay"])
        #expect(map["place"] as? String == "sofa")
        #expect(map["activity"] as? String == "resting with tea")
        #expect(map["objects"] as? [String] == ["cup", "cushion"])
        #expect(map["timeOfDay"] as? String == "afternoon")
    }

    @Test("a scene over the rule limits is sent as none")
    func sceneOverLimits() {
        let tooMany = LetterScene(place: "sofa", activity: "resting with tea", objects: ["a", "b", "c", "d"], timeOfDay: .night)
        #expect(LetterDocument(letter.with(scene: tooMany)).scene == nil)
        let tooLong = LetterScene(place: String(repeating: "x", count: 41), activity: "resting with tea", objects: [], timeOfDay: .night)
        #expect(LetterDocument(letter.with(scene: tooLong)).scene == nil)
    }

    @Test("the debug line shows the letter's counts and days, never its text")
    func debugText() {
        let status = LetterStatus(notes: 12, waitingDay: letterDay, waitingSource: .onDevice)
        #expect(status.debugText == "letter 12 notes, 2026-11-29 waiting (on device)")
        #expect(
            LetterStatus(sentDay: LocalDate(year: 2026, month: 11, day: 28), error: "TestFailure: denied").debugText
                == "letter 0 notes, 2026-11-28 sent, failed - TestFailure: denied"
        )
        #expect(LetterStatus(notes: 1, waitingDay: letterDay, waitingSource: .inCloud).debugText == "letter 1 notes, 2026-11-29 waiting (cloud)")
        #expect(
            debugStatusLine(caption: CaptionStatus(), light: RoomLightReading(), letter: status.debugText, householdError: "offline", cameraError: nil, ids: nil)
                == "Debug: tap to caption the next frame | light - | letter 12 notes, 2026-11-29 waiting (on device) | sync - offline"
        )
    }

    @Test("debug status shows the debug clock's choice after the letter")
    func debugClockInLine() {
        #expect(
            debugStatusLine(caption: CaptionStatus(), light: RoomLightReading(), letter: "letter 0 notes", clock: "clock 7:05 (-438 min)", householdError: nil, cameraError: nil, ids: nil)
                == "Debug: tap to caption the next frame | light - | letter 0 notes | clock 7:05 (-438 min)"
        )
    }
}
