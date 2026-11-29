import Testing
@testable import KioskCore

@Suite("RoomScreenState")
struct RoomScreenStateTests {

    private let code = PairingCode(code: "817962", expiresAtMillis: 1_000)!
    private let haruto = KioskMessage(from: "Haruto", text: "We won on Sunday!")
    private let caption = CaptionEntry(id: "c1", capturedAtMillis: 1, text: "Quiet room.", source: .inCloud)

    @Test("an unpaired household shows its code, without Done")
    func unpaired() {
        let state = RoomScreenState(household: HouseholdState(householdId: "h", pairingCode: code), night: false, latest: nil, wallWords: haruto, debugStatus: nil)
        #expect(state.pairingCode == "817 962")
        #expect(state.infoCard == .pairing(code: "817 962", withDone: false))
        #expect(state.route == NoteRoute.none)
    }

    @Test("Show pairing code adds Done; a paired household hides the code and shows the words")
    func paired() {
        let paired = HouseholdState(householdId: "h", pairingCode: code, familyMemberCount: 1)
        let extra = RoomScreenState(household: paired.withExtraPairing(true), night: true, latest: caption, wallWords: nil, debugStatus: "Debug: x")
        #expect(extra.infoCard == .pairing(code: "817 962", withDone: true))
        #expect(extra.route == .cloud)
        #expect(extra.night)
        #expect(extra.debugStatus == "Debug: x")
        let words = RoomScreenState(household: paired, night: false, latest: caption, wallWords: haruto, debugStatus: nil)
        #expect(words.pairingCode == nil)
        #expect(words.infoCard == .words(haruto))
    }

    @Test("the photo that hangs comes with the screen's state, for the frame's tap; none by default")
    func hungPhoto() {
        let hung = HungWallPhoto(id: "p1", words: haruto)
        let state = RoomScreenState(household: HouseholdState(householdId: "h"), night: true, latest: nil, wallWords: nil, hungPhoto: hung, debugStatus: nil)
        #expect(state.hungPhoto == hung)
        #expect(state.infoCard == nil, "at night the card under the clock stays away; the large view has the words")
        #expect(RoomScreenState().hungPhoto == nil)
    }

    @Test("no code and no words: no card")
    func nothing() {
        #expect(RoomScreenState().infoCard == nil)
    }
}
