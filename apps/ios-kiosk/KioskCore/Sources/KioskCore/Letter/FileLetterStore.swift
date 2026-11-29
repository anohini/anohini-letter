import Foundation

/// At most this many notes are kept; beyond it the oldest go (a day has far fewer).
public let maxStoredNotes = 500

private let notesFileName = "notes.tsv"
private let stateFileName = "letter.txt"

/// The day's notes and the letter waiting to be sent, on the kiosk only.
public protocol LetterStore: Sendable {
    /// The notes kept so far, oldest first.
    func notes() throws -> [DayNote]
    func addNote(_ note: DayNote) throws
    func removeNotes(_ ids: Set<String>) throws
    func state() throws -> LetterState
    func saveState(_ state: LetterState) throws
}

/// Thrown when the letter files cannot be written or deleted.
public struct LetterStoreError: Error, LocalizedError {
    public let message: String

    public var errorDescription: String? { message }
}

/// `LetterStore` in one private directory (port of Android's `FileLetterStore`): on the kiosk
/// `Application Support/letter`, excluded from iCloud and device backups and never uploaded
/// (the day's notes never leave the kiosk; only the finished letter does, when it is sent).
/// Plain file I/O, so it is tested on the Mac; every write is atomic (a temporary file,
/// then renamed), so a crash never leaves half a file. Thread-safe. Nothing is created until
/// something is saved.
public final class FileLetterStore: LetterStore, @unchecked Sendable {
    private let directory: URL
    private let maxNotes: Int
    private let lock = NSLock()

    public init(directory: URL, maxNotes: Int = maxStoredNotes) {
        self.directory = directory
        self.maxNotes = maxNotes
    }

    /// The kiosk's letter directory under Application Support.
    public static func directory(applicationSupport: URL) -> URL {
        applicationSupport.appendingPathComponent("letter", isDirectory: true)
    }

    public func notes() throws -> [DayNote] {
        try locked { try readNotes() }
    }

    public func addNote(_ note: DayNote) throws {
        try locked { try write(notesFile, encodeNotes(Array((try readNotes() + [note]).suffix(maxNotes)))) }
    }

    /// The day's notes are deleted from the device once its letter exists; no file is left when none remain.
    public func removeNotes(_ ids: Set<String>) throws {
        guard !ids.isEmpty else { return }
        try locked {
            let kept = try readNotes().filter { !ids.contains($0.id) }
            if !kept.isEmpty { return try write(notesFile, encodeNotes(kept)) }
            guard FileManager.default.fileExists(atPath: notesFile.path) else { return }
            do {
                try FileManager.default.removeItem(at: notesFile)
            } catch {
                throw LetterStoreError(message: "Could not delete the day's notes: \(describeError(error))")
            }
        }
    }

    public func state() throws -> LetterState {
        try locked { try read(stateFile).map(decodeState) ?? LetterState() }
    }

    public func saveState(_ state: LetterState) throws {
        try locked { try write(stateFile, encodeState(state)) }
    }

    // MARK: - Private

    private var notesFile: URL { directory.appendingPathComponent(notesFileName) }
    private var stateFile: URL { directory.appendingPathComponent(stateFileName) }

    private func readNotes() throws -> [DayNote] {
        try read(notesFile).map(decodeNotes) ?? []
    }

    /// The file's text, or nil when there is no such file.
    private func read(_ file: URL) throws -> String? {
        guard FileManager.default.fileExists(atPath: file.path) else { return nil }
        return try String(contentsOf: file, encoding: .utf8)
    }

    private func write(_ file: URL, _ text: String) throws {
        try ensureDirectory()
        do {
            try Data(text.utf8).write(to: file, options: [.atomic])
        } catch {
            throw LetterStoreError(message: "Could not write \(file.lastPathComponent): \(describeError(error))")
        }
    }

    /// Creates the directory on the first write and keeps it (and so the files in it) out of backups.
    private func ensureDirectory() throws {
        var isDirectory: ObjCBool = false
        let exists = FileManager.default.fileExists(atPath: directory.path, isDirectory: &isDirectory)
        do {
            if !exists || !isDirectory.boolValue {
                try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            }
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            var excluded = directory
            try excluded.setResourceValues(values)
        } catch {
            throw LetterStoreError(message: "Could not create the letter directory: \(describeError(error))")
        }
    }

    private func locked<T>(_ body: () throws -> T) throws -> T {
        lock.lock()
        defer { lock.unlock() }
        return try body()
    }
}
