import Foundation
@testable import KioskCore

/// A `LetterStore` in memory; `notesKept` and `saved` are what a restart would read.
final class MemoryLetterStore: LetterStore, @unchecked Sendable {
    private let lock = NSLock()
    private var notesValue: [DayNote] = []
    private var savedValue = LetterState()

    var notesKept: [DayNote] { lock.withLock { notesValue } }

    var saved: LetterState {
        get { lock.withLock { savedValue } }
        set { lock.withLock { savedValue = newValue } }
    }

    func notes() throws -> [DayNote] { notesKept }

    func addNote(_ note: DayNote) throws { lock.withLock { notesValue = notesValue + [note] } }

    func removeNotes(_ ids: Set<String>) throws { lock.withLock { notesValue = notesValue.filter { !ids.contains($0.id) } } }

    func state() throws -> LetterState { saved }

    func saveState(_ state: LetterState) throws { saved = state }
}

/// Writes "A letter from N notes." on the device; fails `failuresLeft` times first.
final class FakeLetterAuthor: LetterAuthor, @unchecked Sendable {
    private let lock = NSLock()
    private var callsValue: [[DayNote]] = []
    private var failures: Int

    init(failuresLeft: Int = 0) {
        failures = failuresLeft
    }

    var calls: [[DayNote]] { lock.withLock { callsValue } }

    func write(notes: [DayNote]) async throws -> LetterDraft {
        let fail = lock.withLock { () -> Bool in
            callsValue.append(notes)
            guard failures > 0 else { return false }
            failures -= 1
            return true
        }
        if fail { throw TestFailure(message: "every model failed") }
        return LetterDraft(text: "A letter from \(notes.count) notes.", source: .onDevice)
    }
}

/// Always writes the quiet day's line, as a model might.
struct QuietLetterAuthor: LetterAuthor {
    func write(notes: [DayNote]) async throws -> LetterDraft {
        LetterDraft(text: quietDayLetter, source: .onDevice)
    }
}

/// Keeps every letter sent; fails `failuresLeft` times first.
final class FakeLetterOutbox: LetterOutbox, @unchecked Sendable {
    private let lock = NSLock()
    private var sentValue: [DailyLetter] = []
    private var failures: Int

    init(failuresLeft: Int = 0) {
        failures = failuresLeft
    }

    var sent: [DailyLetter] { lock.withLock { sentValue } }

    func send(_ letter: DailyLetter) async throws {
        let fail = lock.withLock { () -> Bool in
            guard failures > 0 else {
                sentValue.append(letter)
                return false
            }
            failures -= 1
            return true
        }
        if fail { throw TestFailure(message: "permission denied") }
    }
}

let sofaScene = LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup"], timeOfDay: .afternoon)

/// Answers `scene` (or fails) and keeps the letters it was asked about.
final class FakeSceneAuthor: SceneAuthor, @unchecked Sendable {
    private let lock = NSLock()
    private var callsValue: [String] = []
    let scene: LetterScene?
    let fails: Bool

    init(scene: LetterScene? = sofaScene, fails: Bool = false) {
        self.scene = scene
        self.fails = fails
    }

    var calls: [String] { lock.withLock { callsValue } }

    func describe(letterText: String) async throws -> LetterScene? {
        lock.withLock { callsValue.append(letterText) }
        if fails { throw TestFailure(message: "every model failed") }
        return scene
    }
}
