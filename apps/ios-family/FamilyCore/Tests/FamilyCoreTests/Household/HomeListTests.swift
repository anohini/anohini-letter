import Testing
@testable import FamilyCore

@Suite("Pairing code input")
struct PairingCodeTests {
    @Test("accepts six digits, also grouped as on the home terminal")
    func normalizes() {
        #expect(normalizePairingCode("123456") == "123456")
        #expect(normalizePairingCode("123 456") == "123456")
        #expect(normalizePairingCode(" 123 456 ") == "123456")
        #expect(normalizePairingCode("12345") == nil)
        #expect(normalizePairingCode("1234567") == nil)
        #expect(normalizePairingCode("12345a") == nil)
        #expect(normalizePairingCode("１２３４５６") == nil)
    }

    @Test("the field keeps digits only, at most six")
    func sanitizes() {
        #expect(sanitizePairingCodeInput("123 456") == "123456")
        #expect(sanitizePairingCodeInput("12-34-56-78") == "123456")
        #expect(sanitizePairingCodeInput("abc") == "")
    }

    @Test("shown in two groups of three")
    func groups() {
        #expect(groupedPairingCode("123456") == "123 456")
        #expect(groupedPairingCode("1234") == "123 4")
        #expect(groupedPairingCode("123") == "123")
        #expect(groupedPairingCode("") == "")
    }
}

@Suite("Home list")
struct HomeListTests {
    @Test("adds homes in order with the typed label")
    func adds() {
        let list = HomeList().adding(householdId: "h1", label: " Mom ").adding(householdId: "h2", label: "Dad's parents")
        #expect(list.homes == [Home(householdId: "h1", label: "Mom"), Home(householdId: "h2", label: "Dad's parents")])
    }

    @Test("a blank label becomes Home, then Home 2, Home 3")
    func defaultLabels() {
        let list = HomeList().adding(householdId: "h1", label: "").adding(householdId: "h2", label: "  ").adding(householdId: "h3", label: "")
        #expect(list.homes.map(\.label) == ["Home", "Home 2", "Home 3"])
        let renamed = list.renaming("h1", to: "Mom").adding(householdId: "h4", label: "")
        #expect(renamed.home("h4")?.label == "Home")
    }

    @Test("labels are one line of at most 20 characters")
    func labelLimit() {
        let list = HomeList().adding(householdId: "h1", label: "Grandma and Grandpa Tanaka\nin Nagano")
        #expect(list.home("h1")?.label == "Grandma and Grandpa")
        #expect(homeLabelInput("a\nb") == "a b")
    }

    @Test("pairing a home again keeps its place; a typed label renames it")
    func pairsAgain() {
        let list = HomeList().adding(householdId: "h1", label: "Mom").adding(householdId: "h2", label: "Dad")
        #expect(list.adding(householdId: "h1", label: "").homes == list.homes)
        #expect(list.adding(householdId: "h1", label: "Mother").homes.map(\.label) == ["Mother", "Dad"])
    }

    @Test("renames and removes without touching the others")
    func renamesAndRemoves() {
        let list = HomeList().adding(householdId: "h1", label: "Mom").adding(householdId: "h2", label: "Dad")
        #expect(list.renaming("h2", to: "Father").homes.map(\.label) == ["Mom", "Father"])
        #expect(list.renaming("h2", to: "   ") == list)
        #expect(list.renaming("h9", to: "X") == list)
        #expect(list.removing("h1").homes == [Home(householdId: "h2", label: "Dad")])
        #expect(list.removing("h9") == list)
        #expect(list.keeping(["h2"]).homes.map(\.householdId) == ["h2"])
    }
}

@Suite("Home store")
struct HomeStoreTests {
    @Test("saves and loads the homes in order for the same uid")
    func roundTrip() {
        let storage = MemoryStorage()
        let store = KeyValueHomeStore(storage: storage)
        let homes = HomeList().adding(householdId: "h1", label: "Mom").adding(householdId: "h2", label: "Dad")
        #expect(store.save(uid: "uid-1", homes: homes))
        #expect(KeyValueHomeStore(storage: storage).load(uid: "uid-1") == homes)
    }

    @Test("another uid's homes read as none")
    func otherUid() {
        let storage = MemoryStorage()
        let store = KeyValueHomeStore(storage: storage)
        store.save(uid: "uid-1", homes: HomeList().adding(householdId: "h1", label: "Mom"))
        #expect(store.load(uid: "uid-2").isEmpty)
    }

    @Test("nothing stored, a broken record, or an unknown version is no homes")
    func emptyOrBroken() {
        #expect(KeyValueHomeStore(storage: MemoryStorage()).load(uid: "uid-1").isEmpty)
        #expect(KeyValueHomeStore(storage: MemoryStorage(["homes": "{not json"])).load(uid: "uid-1").isEmpty)
        let future = #"{"version":2,"uid":"uid-1","homes":[{"householdId":"h1","label":"Mom"}]}"#
        #expect(KeyValueHomeStore(storage: MemoryStorage(["homes": future])).load(uid: "uid-1").isEmpty)
    }

    @Test("a single household stored the old way moves into the list")
    func migratesLegacy() {
        let storage = MemoryStorage(["familyUid": "uid-1", "householdId": "h1"])
        let store = KeyValueHomeStore(storage: storage)
        #expect(store.load(uid: "uid-1").homes == [Home(householdId: "h1", label: "Home")])
        #expect(storage.string(forKey: "familyUid") == nil)
        #expect(storage.string(forKey: "householdId") == nil)
        #expect(store.load(uid: "uid-1").homes == [Home(householdId: "h1", label: "Home")])
    }

    @Test("an old record of another uid is not migrated; a refused save keeps it")
    func legacyEdgeCases() {
        let otherUid = MemoryStorage(["familyUid": "uid-0", "householdId": "h1"])
        #expect(KeyValueHomeStore(storage: otherUid).load(uid: "uid-1").isEmpty)
        #expect(otherUid.string(forKey: "householdId") == "h1")

        let refusing = MemoryStorage(["familyUid": "uid-1", "householdId": "h1"], refusesWrites: true)
        #expect(KeyValueHomeStore(storage: refusing).load(uid: "uid-1").count == 1)
        #expect(refusing.string(forKey: "householdId") == "h1")
    }
}

@Suite("Home selection")
struct HomeSelectionTests {
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")

    @Test("no homes: pairing")
    func none() {
        #expect(homesView(homes: HomeList(), tab: nil) == nil)
    }

    @Test("one home shows its TODAY")
    func one() {
        #expect(homesView(homes: HomeList([mom]), tab: nil) == .today(mom))
        #expect(homesView(homes: HomeList([mom]), tab: .all) == .today(mom))
        #expect(homesView(homes: HomeList([mom]), tab: .home("gone")) == .today(mom))
    }

    @Test("two homes: All is the overview, a home's tab its TODAY")
    func several() {
        let homes = HomeList([mom, dad])
        #expect(homesView(homes: homes, tab: nil) == .overview)
        #expect(homesView(homes: homes, tab: .all) == .overview)
        #expect(homesView(homes: homes, tab: .home("h2")) == .today(dad))
        #expect(homesView(homes: homes, tab: .home("removed")) == .overview)
        #expect(homesView(homes: homes, tab: .add) == .overview)
    }
}
