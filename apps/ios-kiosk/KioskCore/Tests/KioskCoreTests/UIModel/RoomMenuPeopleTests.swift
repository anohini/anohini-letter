import Testing
@testable import KioskCore

@MainActor
@Suite("RoomMenuPages: People")
struct RoomMenuPeopleTests {

    private let recorder = MenuRecorder()

    private func content(_ page: RoomMenuPage, release: Bool = false) -> RoomMenuContent {
        roomMenuContent(
            page: page,
            actions: release ? recorder.releaseActions : recorder.debugActions,
            openPeople: { self.recorder.calls.append("people") },
            openPage: { self.recorder.page = $0 },
            close: { self.recorder.calls.append("close") }
        )
    }

    @Test("paired, debug builds open on the pairing code, People and Debug")
    func debugTop() {
        #expect(content(.top).entries.map(\.label) == [showPairingCodeLabel, peopleLabel, debugPageLabel])
    }

    @Test("release builds have People between the pairing code and the photos")
    func release() {
        #expect(content(.top, release: true).entries.map(\.label) == [showPairingCodeLabel, peopleLabel, "Show family photos"])
    }

    @Test("People closes the menu, then opens the panel")
    func opens() {
        content(.top).entries.first { $0.label == peopleLabel }?.onClick()
        #expect(recorder.calls == ["close", "people"])
    }

    @Test("People is not on the debug page, and not there before pairing")
    func absent() {
        #expect(!content(.debug).entries.map(\.label).contains(peopleLabel))
        #expect(!recorder.content(.top).entries.map(\.label).contains(peopleLabel))
    }
}
