/// One note Ano wrote during the day (a caption, sent to the family or not), kept on the
/// kiosk only until the day's letter is written. Never uploaded as a note. (Port of
/// Android's `letter/DailyLetter.kt`.)
public struct DayNote: Equatable, Sendable {
    /// The caption's id.
    public let id: String
    /// Epoch milliseconds of the frame the note describes.
    public let capturedAtMillis: Int64
    public let text: String
    /// The route that wrote the note.
    public let source: CaptionSource

    public init(id: String, capturedAtMillis: Int64, text: String, source: CaptionSource) {
        self.id = id
        self.capturedAtMillis = capturedAtMillis
        self.text = text
        self.source = source
    }

    /// This note with `text` instead.
    public func with(text: String) -> DayNote {
        DayNote(id: id, capturedAtMillis: capturedAtMillis, text: text, source: source)
    }
}

extension CaptionEntry {
    public func toDayNote() -> DayNote {
        DayNote(id: id, capturedAtMillis: capturedAtMillis, text: text, source: source)
    }
}

/// A finished letter's text and the route that wrote it.
public struct LetterDraft: Equatable, Sendable {
    public let text: String
    public let source: CaptionSource

    public init(text: String, source: CaptionSource) {
        self.text = text
        self.source = source
    }
}

/// Ano's letter about one `day`, written on the kiosk from that day's notes. Kept on the
/// kiosk until it is sent: `households/{id}/letters/{day}`.
public struct DailyLetter: Equatable, Sendable {
    /// The day the letter is about (`LetterSchedule.dayOf`), also its document id.
    public let day: LocalDate
    public let text: String
    public let source: CaptionSource
    public let writtenAtMillis: Int64
    /// When the room turned light in the morning (she is up); nil until then, or if no morning was seen.
    public let upAtMillis: Int64?
    /// The moment Ano's illustration draws, written from the finished text; nil: no picture.
    public let scene: LetterScene?

    public init(day: LocalDate, text: String, source: CaptionSource, writtenAtMillis: Int64, upAtMillis: Int64?, scene: LetterScene? = nil) {
        self.day = day
        self.text = text
        self.source = source
        self.writtenAtMillis = writtenAtMillis
        self.upAtMillis = upAtMillis
        self.scene = scene
    }

    /// This letter with the morning's time `upAtMillis`.
    public func with(upAtMillis: Int64?) -> DailyLetter {
        DailyLetter(day: day, text: text, source: source, writtenAtMillis: writtenAtMillis, upAtMillis: upAtMillis, scene: scene)
    }

    /// This letter with `scene` instead.
    public func with(scene: LetterScene?) -> DailyLetter {
        DailyLetter(day: day, text: text, source: source, writtenAtMillis: writtenAtMillis, upAtMillis: upAtMillis, scene: scene)
    }
}

/// What the kiosk keeps about the letters, beside the day's notes.
public struct LetterState: Equatable, Sendable {
    /// The last day a letter was written for: each day gets one letter.
    public let writtenDay: LocalDate?
    /// The finished letter waiting to be sent; at most one.
    public let pending: DailyLetter?
    /// The last day whose letter was sent (debug line).
    public let lastSentDay: LocalDate?

    public init(writtenDay: LocalDate? = nil, pending: DailyLetter? = nil, lastSentDay: LocalDate? = nil) {
        self.writtenDay = writtenDay
        self.pending = pending
        self.lastSentDay = lastSentDay
    }

    /// This state with `pending` instead (nil: no letter waits).
    public func with(pending: DailyLetter?) -> LetterState {
        LetterState(writtenDay: writtenDay, pending: pending, lastSentDay: lastSentDay)
    }

    /// This state with the letter of `writtenDay` waiting.
    public func with(writtenDay: LocalDate, pending: DailyLetter) -> LetterState {
        LetterState(writtenDay: writtenDay, pending: pending, lastSentDay: lastSentDay)
    }

    /// This state after the letter of `lastSentDay` was sent, with `pending` still waiting.
    public func with(pending: DailyLetter?, lastSentDay: LocalDate) -> LetterState {
        LetterState(writtenDay: writtenDay, pending: pending, lastSentDay: lastSentDay)
    }
}
