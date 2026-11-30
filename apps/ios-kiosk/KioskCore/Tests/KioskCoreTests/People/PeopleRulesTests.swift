import Testing
@testable import KioskCore

@Suite("Person names")
struct PersonNameTests {

    @Test("a name is trimmed and kept as typed")
    func trimmed() {
        #expect(sanitizePersonName("  Hana ") == "Hana")
        #expect(sanitizePersonName("Mary-Jane O'Neil") == "Mary-Jane O'Neil")
        #expect(sanitizePersonName("Zoë") == "Zoë")
        #expect(sanitizePersonName("はな") == "はな")
        #expect(sanitizePersonName("D\u{2019}Arcy") == "D\u{2019}Arcy")
    }

    @Test("1 to 20 characters, counted as Unicode scalars")
    func length() {
        #expect(sanitizePersonName(String(repeating: "a", count: maxPersonNameLength)) != nil)
        #expect(sanitizePersonName(String(repeating: "a", count: maxPersonNameLength + 1)) == nil)
        #expect(sanitizePersonName("") == nil)
        #expect(sanitizePersonName("   ") == nil)
        #expect(maxPersonNameLength == 20)
    }

    @Test("digits, punctuation and symbols are refused, and a name needs a letter")
    func letters() {
        #expect(sanitizePersonName("Hana2") == nil)
        #expect(sanitizePersonName("Hana!") == nil)
        #expect(sanitizePersonName("\"Hana\"") == nil)
        #expect(sanitizePersonName("Hana\nKen") == nil)
        #expect(sanitizePersonName("- '") == nil)
        #expect(sanitizePersonName("🙂") == nil)
    }

    @Test("names are the same ignoring case")
    func sameName() {
        #expect(isSamePersonName("Hana", "hana"))
        #expect(isSamePersonName("ZOË", "zoë"))
        #expect(!isSamePersonName("Hana", "Hanna"))
    }
}

@Suite("People rules")
struct PeopleRulesTests {

    private let hana = fakePerson("a", "Hana", addedAt: 300)
    private let ken = fakePerson("b", "Ken", addedAt: 100)
    private let yui = fakePerson("c", "Yui", addedAt: 200)

    @Test("people are listed in the order they were added, then by ID")
    func order() {
        #expect(sortedPeople([hana, ken, yui]).map(\.name) == ["Ken", "Yui", "Hana"])
        let twins = [fakePerson("z", "Zed", addedAt: 5), fakePerson("m", "Mo", addedAt: 5)]
        #expect(sortedPeople(twins).map(\.id) == ["m", "z"])
    }

    @Test("a person is found by name in any case")
    func find() {
        #expect(person(named: "HANA", in: [ken, hana])?.id == "a")
        #expect(person(named: "Aki", in: [ken, hana]) == nil)
    }

    @Test("a new valid name is added, trimmed")
    func add() {
        #expect(addPlan(rawName: " Aki ", people: [hana]) == .add(name: "Aki"))
    }

    @Test("an invalid name adds nobody")
    func invalid() {
        #expect(addPlan(rawName: "Aki7", people: []) == .invalidName)
    }

    @Test("the same name in any case replaces that person's photo, never a second person")
    func replace() {
        #expect(addPlan(rawName: "hana", people: [ken, hana]) == .replace(hana))
    }

    @Test("at four people a new name is refused, but a known one can still get a new photo")
    func full() {
        let four = [hana, ken, yui, fakePerson("d", "Aki")]
        #expect(maxPeople == 4)
        #expect(addPlan(rawName: "Mio", people: four) == .full)
        #expect(addPlan(rawName: "KEN", people: four) == .replace(ken))
        #expect(addPlan(rawName: "Mio", people: Array(four.prefix(3))) == .add(name: "Mio"))
    }
}
