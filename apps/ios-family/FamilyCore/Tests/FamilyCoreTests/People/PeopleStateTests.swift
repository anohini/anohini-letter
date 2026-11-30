import Foundation
import Testing
@testable import FamilyCore

/// A home's people on this phone: the entries the screens show and the portrait drawing steps.
@Suite("People state")
struct PeopleStateTests {

    private let ken = person("p-ken", "Ken", addedBy: "uid-kiosk", at: 10)
    private let hana = person("p-hana", "Hana", addedBy: "uid-me", at: 20)

    private var loaded: PeopleState {
        PeopleState()
            .withList([hana, ken])
            .withPortraits([portrait("p-ken", 3)])
            .withUids(my: "uid-me", kiosk: "uid-kiosk")
    }

    @Test("nothing is known until both listeners answer")
    func loading() {
        #expect(!PeopleState().isLoaded)
        #expect(!PeopleState().withList([]).isLoaded)
        #expect(!PeopleState().canAdd)
        #expect(PeopleState().withList([]).withPortraits([]).isLoaded)
        #expect(PeopleState().withList([]).canAdd)
    }

    @Test("entries in the order added, with portrait, status and who added them")
    func entries() {
        let entries = loaded.entries
        #expect(entries.map(\.name) == ["Ken", "Hana"])
        #expect(entries[0].portrait == portrait("p-ken", 3))
        #expect(entries[0].status == .drawn)
        #expect(entries[0].origin == .homeTerminal)
        #expect(entries[1].portrait == nil)
        #expect(entries[1].status == .missing)
        #expect(entries[1].origin == .thisPhone)
        #expect(loaded.entry("p-hana")?.name == "Hana")
        #expect(loaded.entry("gone") == nil)
    }

    @Test("four people: no room for another")
    func full() {
        let four = loaded.withList([ken, hana, person("p3", "Yui"), person("p4", "Sora")])
        #expect(!four.canAdd)
        #expect(loaded.canAdd)
    }

    @Test("drawing, then drawn: the portrait shows at once")
    func drawn() {
        let drawing = loaded.drawingStarted("p-hana")
        #expect(drawing.entry("p-hana")?.status == .drawing)
        let done = drawing.drawingFinished("p-hana", outcome: .drawn(portrait("p-hana", 5)))
        #expect(done.entry("p-hana")?.status == .drawn)
        #expect(done.entry("p-hana")?.portrait == portrait("p-hana", 5))
    }

    @Test("drawing again keeps the old portrait under the spinner")
    func againKeepsOld() {
        let drawing = loaded.drawingStarted("p-ken")
        #expect(drawing.entry("p-ken")?.status == .drawing)
        #expect(drawing.entry("p-ken")?.portrait == portrait("p-ken", 3))
    }

    @Test("a failed drawing says so until drawn again or a portrait arrives")
    func failed() {
        let failed = loaded.drawingStarted("p-ken").drawingFinished("p-ken", outcome: .failed(.network))
        #expect(failed.entry("p-ken")?.status == .failed)
        #expect(failed.entry("p-ken")?.portrait == portrait("p-ken", 3))
        #expect(failed.drawingStarted("p-ken").entry("p-ken")?.status == .drawing)
        // The same portrait again from the listener changes nothing; a new one clears it.
        #expect(failed.withPortraits([portrait("p-ken", 3)]).entry("p-ken")?.status == .failed)
        #expect(failed.withPortraits([portrait("p-ken", 6)]).entry("p-ken")?.status == .drawn)
        let refused = loaded.drawingStarted("p-hana").drawingFinished("p-hana", outcome: .noImage)
        #expect(refused.entry("p-hana")?.status == .failed)
    }

    @Test("a cancelled drawing leaves no spinner and no failure")
    func cancelled() {
        let cancelled = loaded.drawingStarted("p-hana").drawingCancelled("p-hana")
        #expect(cancelled.entry("p-hana")?.status == .missing)
    }

    @Test("someone this phone just added shows before the listener brings them, once")
    func including() {
        let yui = person("p-yui", "Yui", addedBy: "", at: nil)
        let state = loaded.including(yui)
        #expect(state.entries.map(\.name) == ["Ken", "Hana", "Yui"])
        #expect(state.including(yui) == state)
        #expect(loaded.including(ken) == loaded)
    }

    @Test("removed: gone with their portrait; the listener's list drops their failure")
    func removed() {
        let removed = loaded.removing("p-ken")
        #expect(removed.entries.map(\.name) == ["Hana"])
        #expect(removed.portraits["p-ken"] == nil)
        let failed = loaded.drawingStarted("p-ken").drawingFinished("p-ken", outcome: .noImage)
        #expect(failed.withList([hana]).failed.isEmpty)
    }

    @Test("the uids are kept once known")
    func uids() {
        let later = loaded.withUids(my: nil, kiosk: nil)
        #expect(later.myUid == "uid-me")
        #expect(later.kioskUid == "uid-kiosk")
    }
}
