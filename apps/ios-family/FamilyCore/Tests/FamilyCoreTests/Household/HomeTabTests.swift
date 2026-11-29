import Testing
@testable import FamilyCore

@Suite("Home tabs")
struct HomeTabTests {
    private let mom = Home(householdId: "h1", label: "Mom")
    private let kazuko = Home(householdId: "h2", label: "Kazuko")
    private let aunt = Home(householdId: "h3", label: "Aunt")

    @Test("which tabs: All with two or more homes, one per home in order, then +")
    func tabs() {
        #expect(homeTabs(HomeList()).isEmpty)
        #expect(homeTabs(HomeList([mom])) == [.home("h1"), .add])
        #expect(homeTabs(HomeList([mom, kazuko])) == [.all, .home("h1"), .home("h2"), .add])
    }

    @Test("default: All with two or more homes, else the only home; none without homes")
    func defaults() {
        let choice = HomeTabChoice()
        #expect(choice.shown(in: HomeList()) == nil)
        #expect(choice.shown(in: HomeList([mom])) == .home("h1"))
        #expect(choice.shown(in: HomeList([mom, kazuko])) == .all)
    }

    @Test("a tapped tab is shown and remembered; + and unknown tabs change nothing")
    func selecting() {
        let homes = HomeList([mom, kazuko])
        let kazukos = HomeTabChoice().selecting(.home("h2"), in: homes)
        #expect(kazukos.last == .home("h2"))
        #expect(kazukos.shown(in: homes) == .home("h2"))
        #expect(kazukos.selecting(.all, in: homes).shown(in: homes) == .all)
        #expect(kazukos.selecting(.add, in: homes) == kazukos)
        #expect(kazukos.selecting(.home("gone"), in: homes) == kazukos)
        // One home has no All tab.
        let one = HomeList([mom])
        #expect(HomeTabChoice().selecting(.all, in: one) == HomeTabChoice())
    }

    @Test("the last tab opens the app next time, while it is still there")
    func remembered() {
        let storage = MemoryStorage()
        let store = KeyValueLastTabStore(storage: storage)
        #expect(store.load() == nil)
        store.save(.home("h2"))
        #expect(KeyValueLastTabStore(storage: storage).load() == .home("h2"))
        let homes = HomeList([mom, kazuko])
        #expect(HomeTabChoice(last: store.load()).shown(in: homes) == .home("h2"))
        store.save(.all)
        #expect(store.load() == .all)
        // "All" remembered, but one home left: the only home.
        #expect(HomeTabChoice(last: .all).shown(in: HomeList([mom])) == .home("h1"))
        store.save(nil)
        #expect(store.load() == nil)
        store.save(.add)
        #expect(store.load() == nil)
    }

    @Test("a stored value this app does not know is no tab")
    func storedValues() {
        #expect(HomeTab(storageValue: "all") == .all)
        #expect(HomeTab(storageValue: "home:h1") == .home("h1"))
        #expect(HomeTab(storageValue: "home:") == nil)
        #expect(HomeTab(storageValue: "add") == nil)
        #expect(HomeTab(storageValue: "") == nil)
        #expect(HomeTab.home("h1").storageValue == "home:h1")
        #expect(HomeTab.add.storageValue == nil)
    }

    @Test("a home just added opens on its tab")
    func afterAdding() {
        let first = HomeTabChoice().paired("h1")
        #expect(first.shown(in: HomeList([mom])) == .home("h1"))
        let second = first.paired("h2")
        #expect(second.shown(in: HomeList([mom, kazuko])) == .home("h2"))
    }

    @Test("removing the shown home falls back; removing another keeps the tab")
    func afterRemoving() {
        let three = HomeList([mom, kazuko, aunt])
        let onAunt = HomeTabChoice().selecting(.home("h3"), in: three)
        #expect(onAunt.removed("h1").shown(in: three.removing("h1")) == .home("h3"))
        let gone = onAunt.removed("h3")
        #expect(gone.last == nil)
        #expect(gone.shown(in: three.removing("h3")) == .all)
        #expect(gone.shown(in: HomeList([mom])) == .home("h1"))
        // Even unremembered, a removed home's tab never shows.
        #expect(onAunt.shown(in: three.removing("h3")) == .all)
    }
}
