import Testing
@testable import KioskCore

/// The same felt menu over the family's photos: its toggle goes back to Ano's room.
@MainActor
@Suite("RoomMenuPages over the photos")
struct RoomMenuBackgroundTests {
    private let recorder = MenuRecorder()

    private func content(_ page: RoomMenuPage, actions: KioskActions? = nil) -> RoomMenuContent {
        roomMenuContent(
            page: page,
            actions: actions ?? recorder.debugActions,
            background: .photos,
            openPage: { recorder.page = $0 },
            close: { recorder.calls.append("close") }
        )
    }

    @Test("the debug page offers Ano's room instead of the photos")
    func debugPage() {
        #expect(content(.debug).entries.map(\.label).first == "Show Ano's room")
        content(.debug).entries.first?.onClick()
        #expect(recorder.calls == ["close", "background room"])
    }

    @Test("release builds offer Ano's room after the pairing code")
    func release() {
        #expect(content(.top, actions: recorder.releaseActions).entries.map(\.label) == [showPairingCodeLabel, "Show Ano's room"])
    }

    @Test("the room is the default background")
    func defaultIsRoom() {
        let room = roomMenuContent(page: .debug, actions: recorder.debugActions, openPage: { _ in }, close: {})
        #expect(room.entries.map(\.label).first == "Show family photos")
    }
}
