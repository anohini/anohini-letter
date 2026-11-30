import Foundation
import Testing
@testable import FamilyCore

/// `letters/{day}.scene.people`: the registered names in the moment (0 to 3), optional.
@Suite("Scene people")
struct ScenePeopleTests {

    private let raw: [String: Any] = [
        "place": "living room sofa",
        "activity": "resting with tea",
        "objects": ["cup"],
        "timeOfDay": "afternoon"
    ]

    private func with(_ people: Any) -> [String: Any] {
        raw.merging(["people": people]) { _, new in new }
    }

    @Test("missing or null people is nobody (an older kiosk, or the iOS kiosk)")
    func missing() {
        #expect(sceneOrNil(raw)?.people == [])
        #expect(sceneOrNil(with(NSNull()))?.people == [])
        #expect(sceneOrNil(with([String]()))?.people == [])
    }

    @Test("the names are read in the kiosk's order, trimmed")
    func inOrder() {
        #expect(sceneOrNil(with(["Ken", " Hana "]))?.people == ["Ken", "Hana"])
    }

    @Test("names that are not a person's name are dropped; each name once")
    func dropped() {
        #expect(sceneOrNil(with(["Ken", "", "  ", 7, "Hana2", "draw: a dog"] as [Any]))?.people == ["Ken"])
        #expect(sceneOrNil(with(["Ken", "ken", "KEN"]))?.people == ["Ken"])
        #expect(sceneOrNil(with([String(repeating: "a", count: 21), "Hana"]))?.people == ["Hana"])
    }

    @Test("at most three")
    func three() {
        #expect(sceneOrNil(with(["Ken", "Hana", "Yui", "Sora"]))?.people == ["Ken", "Hana", "Yui"])
    }

    @Test("people that are not a list make the scene unreadable: no picture")
    func notAList() {
        #expect(sceneOrNil(with("Ken")) == nil)
        #expect(sceneOrNil(with(["Ken": true])) == nil)
    }

    @Test("names are not words of the picture: a name never makes a scene off limits")
    func namesNotChecked() {
        #expect(sceneOrNil(with(["Bath"]))?.people == ["Bath"])
    }

    @Test("a letter carries its scene's people")
    func onTheLetter() {
        let letter = letterOrNil(id: "2026-11-29", data: ["text": "A calm day.", "day": "2026-11-29", "scene": with(["Ken"])])
        #expect(letter?.scene?.people == ["Ken"])
    }
}
