import Testing
@testable import KioskCore

/// Records what the menu's entries do.
@MainActor
final class MenuRecorder {
    var calls: [String] = []
    var page: RoomMenuPage?

    /// Debug builds: the debug actions are set.
    var debugActions: KioskActions {
        KioskActions(
            onPairAnotherPhone: { self.calls.append("pair") },
            onPairingDone: {},
            onDebugCapture: { self.calls.append("capture") },
            onShowBackground: { self.calls.append("background \($0)") },
            onDebugFamilyMessage: { self.calls.append("family message") },
            onDebugNight: { self.calls.append("night") },
            onDebugNihi: { self.calls.append("nihi") }
        )
    }

    /// Release builds: no debug actions at all.
    var releaseActions: KioskActions {
        KioskActions(
            onPairAnotherPhone: { self.calls.append("pair") },
            onPairingDone: {},
            onDebugCapture: nil,
            onShowBackground: { self.calls.append("background \($0)") }
        )
    }

    func content(_ page: RoomMenuPage, actions: KioskActions? = nil) -> RoomMenuContent {
        roomMenuContent(
            page: page,
            actions: actions ?? debugActions,
            openPage: { self.page = $0 },
            close: { self.calls.append("close") }
        )
    }
}

@MainActor
@Suite("RoomMenuPages")
struct RoomMenuPagesTests {

    private let recorder = MenuRecorder()

    private func labels(_ content: RoomMenuContent) -> [String] { content.entries.map(\.label) }

    @Test("debug builds open on two items, the pairing code and Debug")
    func top() {
        let top = recorder.content(.top)
        #expect(labels(top) == [showPairingCodeLabel, debugPageLabel])
        #expect(!top.showPoses)
        #expect(!top.showDebugStatus)
        #expect(top.back == nil)
    }

    @Test("show pairing code closes the menu and shows a fresh code")
    func showPairingCode() {
        recorder.content(.top).entries.first?.onClick()
        #expect(recorder.calls == ["close", "pair"])
    }

    @Test("Debug turns the panel to the second page without closing it")
    func debugTurnsPage() {
        recorder.content(.top).entries.last?.onClick()
        #expect(recorder.page == .debug)
        #expect(recorder.calls.isEmpty)
    }

    @Test("the debug page has Back, the motions, the settings, every debug action and the debug line")
    func debugPage() {
        let debug = recorder.content(.debug)
        #expect(debug.back?.label == backLabel)
        #expect(debug.showPoses)
        #expect(debug.showDebugStatus)
        #expect(labels(debug) == ["Show family photos", "Caption now", "Show a family message", "Night now", "Nihi comes now"])
        #expect(!labels(debug).contains(showPairingCodeLabel))
    }

    @Test("Back returns to the first page, and the debug actions close the menu first")
    func back() {
        let debug = recorder.content(.debug)
        debug.back?.onClick()
        #expect(recorder.page == .top)
        debug.entries.first { $0.label == "Night now" }?.onClick()
        #expect(recorder.calls == ["close", "night"])
    }

    @Test("Back on the debug page goes back a page, on the first page it closes")
    func pageBack() {
        #expect(RoomMenuPage.debug.back == .top)
        #expect(RoomMenuPage.top.back == nil)
    }

    @Test("release builds keep one page with the motions and the settings, and no Debug")
    func release() {
        let release = recorder.content(.top, actions: recorder.releaseActions)
        #expect(labels(release) == [showPairingCodeLabel, "Show family photos"])
        #expect(release.showPoses)
        #expect(!release.showDebugStatus)
        #expect(release.back == nil)
        #expect(!labels(release).contains(debugPageLabel))
    }

    @Test("release builds never show the debug page, even if asked")
    func releaseNoDebug() {
        #expect(labels(recorder.content(.top, actions: recorder.releaseActions)) == labels(recorder.content(.debug, actions: recorder.releaseActions)))
    }

    @Test("the background toggle closes the menu and switches to the photos")
    func toggleClosesFirst() {
        recorder.content(.debug).entries.first?.onClick()
        #expect(recorder.calls == ["close", "background photos"])
    }
}
