/// Writes the letter from a day's notes (never empty), e.g. with the hybrid model. Throws when no model could.
public protocol LetterAuthor: Sendable {
    func write(notes: [DayNote]) async throws -> LetterDraft
}

/// Writes the scene of Ano's illustration from a finished letter's text (text only, never an
/// image), e.g. with the hybrid model; nil when the letter has no valid scene. Throws when no
/// model could answer.
public protocol SceneAuthor: Sendable {
    func describe(letterText: String) async throws -> LetterScene?
}

/// Sends one finished letter to the family (Firestore), waiting for the household if needed. Throws on failure.
public protocol LetterOutbox: Sendable {
    func send(_ letter: DailyLetter) async throws
}

/// Writes `households/{householdId}/letters/{day}`; sending a day again overwrites it.
public protocol LetterSender: Sendable {
    func send(householdId: String, letter: DailyLetter) async throws
}

/// The daily letter's state for the debug line: counts and days only, never a note's or the letter's text.
public struct LetterStatus: Equatable, Sendable {
    public let notes: Int
    public let waitingDay: LocalDate?
    public let waitingSource: CaptionSource?
    public let sentDay: LocalDate?
    public let error: String?

    public init(notes: Int = 0, waitingDay: LocalDate? = nil, waitingSource: CaptionSource? = nil, sentDay: LocalDate? = nil, error: String? = nil) {
        self.notes = notes
        self.waitingDay = waitingDay
        self.waitingSource = waitingSource
        self.sentDay = sentDay
        self.error = error
    }

    /// This status with `error` instead (nil: none).
    public func with(error: String?) -> LetterStatus {
        LetterStatus(notes: notes, waitingDay: waitingDay, waitingSource: waitingSource, sentDay: sentDay, error: error)
    }

    /// "letter 12 notes, 2026-11-29 waiting (on device), 2026-11-28 sent".
    public var debugText: String {
        let waiting = waitingDay.map { day in "\(day) waiting" + (waitingSource.map { " (\(routeLabel($0)))" } ?? "") }
        let parts: [String?] = ["\(notes) notes", waiting, sentDay.map { "\($0) sent" }, error.map { "failed - \($0)" }]
        return "letter " + parts.compactMap { $0 }.joined(separator: ", ")
    }
}

private func routeLabel(_ source: CaptionSource) -> String {
    switch source {
    case .onDevice: "on device"
    case .inCloud: "cloud"
    }
}

/// What the kiosk shows of the daily letter: its status (debug line) and how many letters
/// were delivered since the kiosk started (Ano posts one into the mailbox for each).
public struct LetterProgress: Equatable, Sendable {
    public let status: LetterStatus
    public let sent: Int

    public init(status: LetterStatus, sent: Int) {
        self.status = status
        self.sent = sent
    }
}
