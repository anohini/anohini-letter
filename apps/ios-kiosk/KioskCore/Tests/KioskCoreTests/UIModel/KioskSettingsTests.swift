import Testing
@testable import KioskCore

@MainActor
final class SettingsRecorder {
    var shown: HomeBackground?
    var counts: [String: Int] = [:]

    func count(_ key: String) -> TapAction { { self.counts[key, default: 0] += 1 } }

    func actions(
        debugCapture: Bool = true,
        familyMessage: Bool = false,
        night: Bool = false,
        morning: Bool = false,
        writeLetter: Bool = false,
        sendLetter: Bool = false,
        wallPhoto: Bool = false,
        toggleRealWallPhotos: Bool = false,
        realWallPhotos: Bool = true,
        postLetter: Bool = false,
        nihi: Bool = false,
        toggleClock: Bool = false,
        clockSet: Bool = false,
        tests: [MenuEntry] = []
    ) -> KioskActions {
        KioskActions(
            onPairAnotherPhone: {},
            onPairingDone: {},
            onDebugCapture: debugCapture ? count("capture") : nil,
            onShowBackground: { self.shown = $0 },
            onDebugFamilyMessage: familyMessage ? count("family") : nil,
            debugTests: tests,
            onDebugNight: night ? count("night") : nil,
            onDebugMorning: morning ? count("morning") : nil,
            onDebugWriteLetter: writeLetter ? count("write") : nil,
            onDebugSendLetter: sendLetter ? count("send") : nil,
            onDebugWallPhoto: wallPhoto ? count("wall") : nil,
            onDebugPostLetter: postLetter ? count("post") : nil,
            onDebugNihi: nihi ? count("nihi") : nil,
            onDebugToggleRealWallPhotos: toggleRealWallPhotos ? count("toggle") : nil,
            debugRealWallPhotos: realWallPhotos,
            onDebugToggleClock: toggleClock ? count("clock") : nil,
            debugClockSet: clockSet
        )
    }
}

@MainActor
@Suite("settingsEntries")
struct KioskSettingsTests {

    private let recorder = SettingsRecorder()

    private func labels(_ entries: [MenuEntry]) -> [String] { entries.map(\.label) }

    @Test("in the room the toggle shows the family photos")
    func roomToggle() {
        let entries = settingsEntries(background: .room, actions: recorder.actions())
        #expect(labels(entries) == ["Show family photos", "Show pairing code", "Caption now"])
        entries.first?.onClick()
        #expect(recorder.shown == .photos)
    }

    @Test("on photos the toggle shows Ano's room")
    func photosToggle() {
        let entries = settingsEntries(background: .photos, actions: recorder.actions())
        #expect(entries.first?.label == "Show Ano's room")
        entries.first?.onClick()
        #expect(recorder.shown == .room)
    }

    @Test("release builds have no caption now")
    func release() {
        #expect(labels(settingsEntries(background: .room, actions: recorder.actions(debugCapture: false))) == ["Show family photos", "Show pairing code"])
    }

    @Test("debug builds can show a sample family message")
    func familyMessage() {
        let entries = settingsEntries(background: .photos, actions: recorder.actions(familyMessage: true))
        #expect(labels(entries) == ["Show Ano's room", "Show pairing code", "Caption now", "Show a family message"])
        entries.last?.onClick()
        #expect(recorder.counts["family"] == 1)
    }

    @Test("debug builds show the family's photos on the wall, and sample pictures only on request")
    func realPhotos() {
        let real = settingsEntries(background: .room, actions: recorder.actions(toggleRealWallPhotos: true))
        #expect(real.last?.label == "Use sample wall pictures")
        real.last?.onClick()
        #expect(recorder.counts["toggle"] == 1)
        let samples = settingsEntries(background: .room, actions: recorder.actions(toggleRealWallPhotos: true, realWallPhotos: false))
        #expect(samples.last?.label == "Use real wall photos")
    }

    @Test("the wall shows the family's photos unless told otherwise")
    func realPhotosByDefault() {
        let actions = KioskActions(onPairAnotherPhone: {}, onPairingDone: {}, onDebugCapture: {}, onShowBackground: { _ in })
        #expect(actions.debugRealWallPhotos)
    }

    @Test("debug builds list their tests after the family message")
    func tests() {
        let tests = [MenuEntry(label: "Test photo composite", onClick: recorder.count("test")), MenuEntry(label: "Test wall frame") {}]
        let entries = settingsEntries(background: .room, actions: recorder.actions(familyMessage: true, tests: tests))
        #expect(labels(entries).suffix(2) == ["Test photo composite", "Test wall frame"])
        entries[entries.count - 2].onClick()
        #expect(recorder.counts["test"] == 1)
    }

    @Test("debug builds can start night and morning")
    func nightMorning() {
        let entries = settingsEntries(background: .room, actions: recorder.actions(night: true, morning: true))
        #expect(labels(entries).suffix(2) == ["Night now", "Morning now"])
        entries[entries.count - 2].onClick()
        entries[entries.count - 1].onClick()
        #expect(recorder.counts["night"] == 1)
        #expect(recorder.counts["morning"] == 1)
    }

    @Test("debug builds can write and send the daily letter now, after the morning")
    func dailyLetter() {
        let entries = settingsEntries(background: .room, actions: recorder.actions(morning: true, writeLetter: true, sendLetter: true, wallPhoto: true))
        #expect(labels(entries).suffix(4) == ["Morning now", "Write the letter now", "Send the letter now", "Hang or swap the photo now"])
        entries[entries.count - 3].onClick()
        entries[entries.count - 2].onClick()
        entries[entries.count - 2].onClick()
        #expect(recorder.counts["write"] == 1)
        #expect(recorder.counts["send"] == 2)
        let release = labels(settingsEntries(background: .room, actions: recorder.actions(debugCapture: false)))
        #expect(!release.contains("Write the letter now"))
        #expect(!release.contains("Send the letter now"))
    }

    @Test("debug builds switch the clock between now and 7:05, right before night and morning")
    func debugClock() {
        let real = settingsEntries(background: .room, actions: recorder.actions(night: true, toggleClock: true))
        #expect(labels(real).suffix(2) == ["Clock: now", "Night now"])
        real[real.count - 2].onClick()
        #expect(recorder.counts["clock"] == 1)
        let set = settingsEntries(background: .room, actions: recorder.actions(toggleClock: true, clockSet: true))
        #expect(labels(set).last == "Clock: 7:05")
    }

    @Test("release builds have no clock entry, and the clock is real time unless told otherwise")
    func noClockInRelease() {
        #expect(!labels(settingsEntries(background: .room, actions: recorder.actions(debugCapture: false))).contains { $0.hasPrefix("Clock") })
        #expect(!recorder.actions().debugClockSet)
        #expect(clockNowLabel == "Clock: now")
        #expect(clockMorningLabel == "Clock: 7:05")
    }

    @Test("the wall-photo entries, posting a letter and Nihi come last, in that order")
    func lastEntries() {
        let entries = settingsEntries(
            background: .room,
            actions: recorder.actions(wallPhoto: true, toggleRealWallPhotos: true, postLetter: true, nihi: true)
        )
        #expect(labels(entries).suffix(4) == ["Hang or swap the photo now", "Use sample wall pictures", "Post a letter (no note sent)", "Nihi comes now"])
        entries[entries.count - 2].onClick()
        #expect(recorder.counts["post"] == 1)
        #expect(recorder.counts["nihi"] == nil)
    }

    @Test("release builds have no Nihi and no post entry")
    func releaseNoNihi() {
        let release = labels(settingsEntries(background: .room, actions: recorder.actions(debugCapture: false)))
        #expect(!release.contains("Nihi comes now"))
        #expect(!release.contains("Post a letter (no note sent)"))
    }
}
