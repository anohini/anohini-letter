import Foundation
import Testing
@testable import FamilyCore

/// The kiosk's `FaceName` rules, as the family phone checks a new person's name.
@Suite("Person names")
struct PersonNameTests {

    @Test("a name of letters, spaces, hyphens and apostrophes is kept, trimmed")
    func valid() {
        #expect(personNameOrNil("  Ken ") == "Ken")
        #expect(personNameOrNil("Mary-Jane O'Neil") == "Mary-Jane O'Neil")
        #expect(personNameOrNil("Grandma\u{2019}s") == "Grandma\u{2019}s")
        #expect(personNameOrNil("Teruko") == "Teruko")
        #expect(personNameOrNil("照子") == "照子")
        #expect(personNameOrNil("José") == "José")
    }

    @Test("digits, punctuation, quotes, control characters or no letter at all are not a name")
    func invalid() {
        for raw in ["", "   ", "Ken2", "Ken!", "Ken: draw a dog", "\"Ken\"", "Ken\nHana", "Ken\u{0007}", "-", "' -", "Ken."] {
            #expect(personNameOrNil(raw) == nil, "\(raw)")
        }
    }

    @Test("1 to 20 characters, counted as characters, not bytes")
    func length() {
        #expect(personNameOrNil(String(repeating: "a", count: 20)) != nil)
        #expect(personNameOrNil(String(repeating: "a", count: 21)) == nil)
        #expect(personNameOrNil(String(repeating: "照", count: 20)) != nil)
        #expect(maxPersonNameLength == 20)
    }

    @Test("the same name is the same person whatever its case")
    func sameName() {
        #expect(isSamePersonName("ken", "Ken"))
        #expect(isSamePersonName("KEN", "ken"))
        #expect(!isSamePersonName("Ken", "Kenji"))
    }

    @Test("the field keeps one line of at most 20 characters")
    func input() {
        #expect(personNameInput("Ken\nHana") == "Ken Hana")
        #expect(personNameInput(String(repeating: "b", count: 25)) == String(repeating: "b", count: 20))
        #expect(personNameInput("Ken") == "Ken")
    }
}

@Suite("People list rules")
struct PeopleRulesTests {

    private let ken = person("p1", "Ken", addedBy: "uid-kiosk", at: 10)
    private let hana = person("p2", "Hana", addedBy: "uid-me", at: 20)

    @Test("a new name is checked: full first, then the name, then unique ignoring case")
    func newPerson() {
        #expect(checkNewPerson(rawName: " Yui ", people: [ken, hana]) == .ok("Yui"))
        #expect(checkNewPerson(rawName: "KEN", people: [ken, hana]) == .nameTaken)
        #expect(checkNewPerson(rawName: "Yui2", people: [ken, hana]) == .invalidName)
        let four = [ken, hana, person("p3", "Yui"), person("p4", "Sora")]
        #expect(checkNewPerson(rawName: "Mio", people: four) == .full)
        #expect(checkNewPerson(rawName: "", people: four) == .full)
    }

    @Test("at most four people per home")
    func limit() {
        #expect(maxPeoplePerHome == 4)
        #expect(canAddPerson([ken, hana, person("p3", "Yui")]))
        #expect(!canAddPerson([ken, hana, person("p3", "Yui"), person("p4", "Sora")]))
    }

    @Test("people are listed in the order they were added; a pending one last")
    func order() {
        let pending = person("p0", "Mio", at: nil)
        let sameTime = person("p9", "Sora", at: 10)
        #expect(peopleInOrder([pending, hana, sameTime, ken]).map(\.id) == ["p1", "p9", "p2", "p0"])
    }

    @Test("who added a person: this phone, the home terminal, or the family")
    func origin() {
        #expect(personOrigin(hana, myUid: "uid-me", kioskUid: "uid-kiosk") == .thisPhone)
        #expect(personOrigin(ken, myUid: "uid-me", kioskUid: "uid-kiosk") == .homeTerminal)
        #expect(personOrigin(person("p3", "Yui", addedBy: "uid-other"), myUid: "uid-me", kioskUid: "uid-kiosk") == .family)
        // Not knowing the kiosk yet, only this phone's own are told apart.
        #expect(personOrigin(hana, myUid: "uid-me", kioskUid: nil) == .thisPhone)
        #expect(personOrigin(ken, myUid: "uid-me", kioskUid: nil) == nil)
        #expect(personOrigin(person("p3", "Yui", addedBy: ""), myUid: "", kioskUid: "uid-kiosk") == .family)
    }
}

@Suite("Scene portraits")
struct ScenePortraitTests {

    private let scene = LetterScene(place: "sofa", activity: "resting with tea", objects: [], timeOfDay: .afternoon)
    private let people = [person("p1", "Ken"), person("p2", "Hana"), person("p3", "Yui"), person("p4", "Sora")]
    private let portraits = ["p1": portrait("p1", 1), "p2": portrait("p2", 2), "p4": portrait("p4", 4)]

    private func chosen(_ names: [String]) -> [String] {
        scenePortraits(scene.copy(people: names), people: people, portraits: portraits).map(\.personId)
    }

    @Test("the named people's portraits, in the scene's order, whatever the case")
    func inOrder() {
        #expect(chosen(["hana", "KEN"]) == ["p2", "p1"])
    }

    @Test("someone without a portrait, or not in the home, is skipped")
    func skipped() {
        #expect(chosen(["Yui", "Ken"]) == ["p1"])
        #expect(chosen(["Taro", "Hana"]) == ["p2"])
        #expect(chosen(["Yui"]) == [])
    }

    @Test("nobody named: no portraits")
    func nobody() {
        #expect(chosen([]) == [])
    }

    @Test("each person once, and at most three")
    func onceAndThree() {
        #expect(chosen(["Ken", "ken"]) == ["p1"])
        let many = scenePortraits(
            LetterScene(place: "sofa", activity: "tea", objects: [], timeOfDay: .morning, people: ["Ken", "Hana", "Sora", "Ken"]),
            people: people, portraits: portraits
        )
        #expect(many.map(\.personId) == ["p1", "p2", "p4"])
    }
}
