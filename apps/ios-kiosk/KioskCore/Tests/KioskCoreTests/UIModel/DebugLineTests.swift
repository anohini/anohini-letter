import Testing
@testable import KioskCore

@Suite("debug line")
struct DebugLineTests {

    @Test("Guided Access joins the end of the debug line")
    func guidedAccess() {
        #expect(debugLine("Debug: tap to caption the next frame", guidedAccess: true) == "Debug: tap to caption the next frame | guided access on")
        #expect(debugLine("Debug: tap to caption the next frame", guidedAccess: false) == "Debug: tap to caption the next frame | guided access off")
    }

    @Test("an empty base line still says Debug")
    func emptyBase() {
        #expect(debugLine("", guidedAccess: true) == "Debug: guided access on")
    }
}
