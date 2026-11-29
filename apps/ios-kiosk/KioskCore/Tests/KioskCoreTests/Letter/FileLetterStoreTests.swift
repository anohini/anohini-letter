import Foundation
import Testing
@testable import KioskCore

/// Port of Android's `FileLetterStoreTest`; each test has its own temporary directory.
@Suite("FileLetterStore")
struct FileLetterStoreTests {
    private let dir: URL
    private let day = letterDay
    private let letter = DailyLetter(
        day: letterDay,
        text: "Someone seemed to make tea. The cat came to the veranda again.",
        source: .inCloud,
        writtenAtMillis: 1_764_420_000_123,
        upAtMillis: nil
    )

    init() {
        dir = FileManager.default.temporaryDirectory
            .appendingPathComponent("letter-store-\(UUID().uuidString)", isDirectory: true)
            .appendingPathComponent("letter", isDirectory: true)
    }

    private func store(maxNotes: Int = 500) -> FileLetterStore {
        FileLetterStore(directory: dir, maxNotes: maxNotes)
    }

    private func note(_ id: String, _ at: Int64, _ text: String = "Someone seems to be reading.") -> DayNote {
        DayNote(id: id, capturedAtMillis: at, text: text, source: .onDevice)
    }

    private func writeRaw(_ name: String, _ text: String) throws {
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        try Data(text.utf8).write(to: dir.appendingPathComponent(name))
    }

    @Test("an empty store has no notes and no letter, and writes no files")
    func empty() throws {
        #expect(try store().notes() == [])
        #expect(try store().state() == LetterState())
        #expect(!FileManager.default.fileExists(atPath: dir.path))
    }

    @Test("notes are kept in order, across restarts")
    func order() throws {
        try store().addNote(note("a", 1))
        try store().addNote(note("b", 2, "The room seems quiet."))
        #expect(try store().notes() == [note("a", 1), note("b", 2, "The room seems quiet.")])
    }

    @Test("a note keeps its route")
    func route() throws {
        try store().addNote(DayNote(id: "a", capturedAtMillis: 1, text: "Someone seems to be reading.", source: .inCloud))
        #expect(try store().notes().first?.source == .inCloud)
    }

    @Test("tabs and line breaks in a note never break the file")
    func tabs() throws {
        try store().addNote(note("a", 1, "Someone\tseems\nto be\r\nreading."))
        #expect(try store().notes().map(\.text) == ["Someone seems to be reading."])
    }

    @Test("removed notes are gone, the others stay")
    func remove() throws {
        let store = store()
        for (index, id) in ["a", "b", "c"].enumerated() { try store.addNote(note(id, Int64(index))) }
        try store.removeNotes(["a", "c"])
        #expect(try self.store().notes().map(\.id) == ["b"])
    }

    @Test("removing every note leaves no notes file on the device")
    func removeAll() throws {
        let store = store()
        try store.addNote(note("a", 1))
        try store.removeNotes(["a"])
        #expect(!FileManager.default.fileExists(atPath: dir.appendingPathComponent("notes.tsv").path))
        #expect(try store.notes() == [])
    }

    @Test("only the newest notes are kept beyond the cap")
    func cap() throws {
        let store = store(maxNotes: 3)
        for index in 1...5 { try store.addNote(note("n\(index)", Int64(index))) }
        #expect(try store.notes().map(\.id) == ["n3", "n4", "n5"])
    }

    @Test("a broken notes line is skipped")
    func brokenNote() throws {
        try writeRaw("notes.tsv", "garbage\na\t5\tON_DEVICE\tSomeone seems to be here.\nb\tx\tON_DEVICE\tbad time\nc\t6\tNOPE\tbad route\n")
        #expect(try store().notes() == [note("a", 5, "Someone seems to be here.")])
    }

    @Test("the letter waiting to be sent and the written day survive a restart")
    func stateSurvives() throws {
        let state = LetterState(writtenDay: day, pending: letter.with(upAtMillis: 1_764_450_000_000), lastSentDay: day.adding(days: -1))
        try store().saveState(state)
        #expect(try store().state() == state)
    }

    @Test("a letter without a morning keeps a nil up time")
    func noMorning() throws {
        try store().saveState(LetterState(writtenDay: day, pending: letter))
        #expect(try store().state().pending?.upAtMillis == nil)
        #expect(try store().state().pending == letter)
    }

    @Test("clearing the letter keeps the days")
    func clearing() throws {
        try store().saveState(LetterState(writtenDay: day, pending: letter))
        try store().saveState(LetterState(writtenDay: day, pending: nil, lastSentDay: day))
        #expect(try store().state() == LetterState(writtenDay: day, pending: nil, lastSentDay: day))
    }

    @Test("a broken state file reads as empty, a broken letter as none")
    func brokenState() throws {
        try writeRaw("letter.txt", "writtenDay=2026-13-40\npendingDay=2026-11-29\npendingText=Hi.\n")
        #expect(try store().state() == LetterState())
    }

    @Test("the waiting letter's scene survives a restart")
    func sceneSurvives() throws {
        let scene = LetterScene(place: "kitchen table", activity: "having tea", objects: ["cup", "teapot", "cat's bowl"], timeOfDay: .morning)
        try store().saveState(LetterState(writtenDay: day, pending: letter.with(scene: scene)))
        #expect(try store().state().pending?.scene == scene)
    }

    @Test("a scene without objects survives a restart")
    func sceneWithoutObjects() throws {
        let scene = LetterScene(place: "veranda", activity: "watching the cat", objects: [], timeOfDay: .evening)
        try store().saveState(LetterState(writtenDay: day, pending: letter.with(scene: scene)))
        #expect(try store().state().pending?.scene == scene)
    }

    @Test("a broken scene reads as none, the letter stays")
    func brokenScene() throws {
        try writeRaw(
            "letter.txt",
            "pendingDay=2026-11-29\npendingWrittenAt=5\npendingSource=ON_DEVICE\npendingText=Hi.\n"
                + "pendingScenePlace=sofa\npendingSceneActivity=resting\npendingSceneObjects=cup\npendingSceneTimeOfDay=noon\n"
        )
        let pending = try #require(try store().state().pending)
        #expect(pending.text == "Hi.")
        #expect(pending.scene == nil)
    }

    @Test("a scene over the limits reads as none")
    func sceneOverLimits() throws {
        try writeRaw(
            "letter.txt",
            "pendingDay=2026-11-29\npendingWrittenAt=5\npendingSource=ON_DEVICE\npendingText=Hi.\n"
                + "pendingScenePlace=sofa\npendingSceneActivity=resting\npendingSceneObjects=a|b|c|d\npendingSceneTimeOfDay=night\n"
        )
        #expect(try #require(try store().state().pending).scene == nil)
    }

    @Test("the files are Android's formats")
    func formats() throws {
        let scene = LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup", "cushion"], timeOfDay: .afternoon)
        let state = LetterState(writtenDay: day, pending: letter.with(upAtMillis: 7).with(scene: scene), lastSentDay: day.adding(days: -1))
        #expect(encodeState(state) == """
            writtenDay=2026-11-29
            lastSentDay=2026-11-28
            pendingDay=2026-11-29
            pendingWrittenAt=1764420000123
            pendingSource=IN_CLOUD
            pendingUpAt=7
            pendingText=Someone seemed to make tea. The cat came to the veranda again.
            pendingScenePlace=sofa
            pendingSceneActivity=resting with tea
            pendingSceneObjects=cup|cushion
            pendingSceneTimeOfDay=afternoon

            """)
        #expect(encodeNotes([note("a", 5, "Someone  seems\there.")]) == "a\t5\tON_DEVICE\tSomeone seems here.\n")
    }

    @Test("the letter directory is kept out of backups")
    func excludedFromBackup() throws {
        try store().addNote(note("a", 1))
        let values = try dir.resourceValues(forKeys: [.isExcludedFromBackupKey])
        #expect(values.isExcludedFromBackup == true)
    }
}
