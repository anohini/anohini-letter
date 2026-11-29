import Foundation
import Testing
@testable import KioskCore

@Suite("RoomCardMessage")
struct RoomCardMessageTests {

    private let zone = TimeZone(identifier: "Asia/Tokyo")!
    private let haruto = KioskMessage(from: "Haruto", text: "We won on Sunday!")

    private var now: Date {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        return calendar.date(from: DateComponents(year: 2026, month: 11, day: 20, hour: 10, minute: 42))!
    }

    private func sentMinutesAgo(_ minutes: Int64, source: CaptionSource = .onDevice) -> SentNote {
        SentNote(atMillis: Int64(now.timeIntervalSince1970 * 1_000) - minutes * 60_000, source: source)
    }

    private func message(family: KioskMessage? = nil, lastSent: SentNote? = nil, cameraAccess: CameraAccess = .granted) -> RoomCardMessage {
        roomCardMessage(cameraAccess: cameraAccess, family: family, lastSent: lastSent, now: now, timeZone: zone)
    }

    @Test("family words come first")
    func familyFirst() {
        #expect(message(family: haruto, lastSent: sentMinutesAgo(1)) == .family(haruto))
    }

    @Test("right after a note is sent the card says Ano told the family, with the route and time")
    func toldFamily() {
        #expect(message(lastSent: sentMinutesAgo(2, source: .inCloud)) == .toldFamily(route: .cloud, timeLabel: "10:40"))
    }

    @Test("told your family lasts ten minutes, then the greeting returns")
    func tenMinutes() {
        guard case .toldFamily = message(lastSent: sentMinutesAgo(9)) else {
            Issue.record("expected toldFamily")
            return
        }
        #expect(message(lastSent: sentMinutesAgo(10)) == .greeting("Good morning."))
    }

    @Test("otherwise a greeting")
    func greeting() {
        #expect(message() == .greeting("Good morning."))
    }

    @Test("camera access off is said before anything else")
    func cameraOff() {
        #expect(message(family: haruto, cameraAccess: .denied) == .cameraOff)
    }

    @Test("greetings follow the time of day")
    func greetings() {
        #expect(greetingFor(hour: 4, minute: 0) == "Good morning.")
        #expect(greetingFor(hour: 11, minute: 59) == "Good morning.")
        #expect(greetingFor(hour: 12, minute: 0) == "Good afternoon.")
        #expect(greetingFor(hour: 17, minute: 59) == "Good afternoon.")
        #expect(greetingFor(hour: 18, minute: 0) == "Good evening.")
        #expect(greetingFor(hour: 3, minute: 59) == "Good evening.")
    }

    @Test("the card shows words for the person at home, never the note")
    func wordsOnly() {
        #expect(message(lastSent: sentMinutesAgo(1)).body == "Ano told your family.")
        #expect(RoomCardMessage.family(haruto).body == "We won on Sunday!")
        #expect(RoomCardMessage.family(haruto).label == "From Haruto")
    }

    @Test("only the told message carries a route and a time")
    func routeAndTime() {
        let told = message(lastSent: sentMinutesAgo(1))
        #expect(told.route == .onDevice)
        #expect(told.label == "10:41")
        #expect(message().route == NoteRoute.none)
        #expect(message().label == nil)
        #expect(RoomCardMessage.family(haruto).route == NoteRoute.none)
        #expect(RoomCardMessage.cameraOff.body == cameraOffNote)
    }

    @Test("words without a name are from your family")
    func unnamed() {
        let unnamed = RoomCardMessage.family(KioskMessage(from: nil, text: "See you on Saturday."))
        #expect(unnamed.label == "From your family")
        #expect(unnamed.body == "See you on Saturday.")
    }

    @Test("the patch under the clock is the route of the last note, none before the first")
    func lastRoute() {
        #expect(lastNoteRoute(nil, earlier: nil) == NoteRoute.none)
        #expect(lastNoteRoute(CaptionEntry(id: "c1", capturedAtMillis: 1, text: "Quiet room.", source: .onDevice), earlier: nil) == .onDevice)
        #expect(lastNoteRoute(CaptionEntry(id: "c2", capturedAtMillis: 2, text: "Quiet room.", source: .inCloud), earlier: nil) == .cloud)
        #expect(NoteRoute(source: nil) == NoteRoute.none)
    }

    @Test("after a restart the stored route shows until this run's first note replaces it")
    func earlierRoute() {
        let storedOnDevice = WrittenNoteRoute(source: .onDevice, atMillis: 1)
        let storedCloud = WrittenNoteRoute(source: .inCloud, atMillis: 1)
        #expect(lastNoteRoute(nil, earlier: storedOnDevice) == .onDevice)
        #expect(lastNoteRoute(nil, earlier: storedCloud) == .cloud)
        #expect(
            lastNoteRoute(CaptionEntry(id: "c3", capturedAtMillis: 2, text: "Quiet room.", source: .inCloud), earlier: storedOnDevice) == .cloud,
            "this run's note wins"
        )
        #expect(
            lastNoteRoute(CaptionEntry(id: "c4", capturedAtMillis: 0, text: "Quiet room.", source: .onDevice), earlier: WrittenNoteRoute(source: .inCloud, atMillis: 9)) == .onDevice,
            "even with an earlier time (the clock was set back)"
        )
        let state = RoomScreenState(household: HouseholdState(householdId: "h"), night: false, latest: nil, earlierNote: storedCloud, wallWords: nil, debugStatus: nil)
        #expect(state.route == .cloud)
    }

    @Test("route patches are described in words")
    func descriptions() {
        #expect(routeWordDescription(.onDevice) == "Written on this device")
        #expect(routeWordDescription(.cloud) == "Written in the cloud")
        #expect(routeWordDescription(NoteRoute.none) == nil)
        #expect(writingDescription == "Writing a note")
    }

    @Test("each route patch names its embroidered image")
    func images() {
        #expect(NoteRoute.onDevice.patchImageName == "patch_word_on_device")
        #expect(NoteRoute.cloud.patchImageName == "patch_word_on_cloud")
        #expect(NoteRoute.none.patchImageName == nil)
    }
}
