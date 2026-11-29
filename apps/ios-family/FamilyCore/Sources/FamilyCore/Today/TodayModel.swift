import Foundation

/*
 * The TODAY screen's pure parts (docs/experience.md section 8, Android `TodayModel.kt`):
 * the letter, this morning's wake-up time, and today's few notable moments with the rest
 * folded away.
 */

/// At most this many of today's notes stand out as moments; the rest wait in the fold.
public let maxMoments = 3

/// Until the first letter arrives, one soft line stands where the letter will be.
public let firstLetterText = "Ano's first letter comes tomorrow morning."

/// Ano signs every letter.
public let letterSignature = "\u{2014} Ano"

/// Today's notes: the newest few stand out (`moments`), the rest are folded (`rest`). Both newest first.
public struct TodayNotes: Equatable, Sendable {
    public let moments: [CaptionEntry]
    public let rest: [CaptionEntry]

    public static let none = TodayNotes(moments: [], rest: [])

    public init(moments: [CaptionEntry], rest: [CaptionEntry]) {
        self.moments = moments
        self.rest = rest
    }
}

/// Where the chevrons under the letter can lead.
public struct LetterNav: Equatable, Sendable {
    public let hasEarlier: Bool
    public let hasLater: Bool
}

/// Splits the notes captured today (local day in `timeZone`) into up to `maxMoments` moments and the rest.
public func todayNotes(_ captions: [CaptionEntry], nowMillis: Int64, timeZone: TimeZone, maxMoments: Int = maxMoments) -> TodayNotes {
    let today = LocalDay(millis: nowMillis, timeZone: timeZone)
    let notes = captions
        .filter { LocalDay(millis: $0.capturedAtMillis, timeZone: timeZone) == today }
        .sorted { $0.capturedAtMillis > $1.capturedAtMillis }
    return TodayNotes(moments: Array(notes.prefix(maxMoments)), rest: Array(notes.dropFirst(maxMoments)))
}

/// One letter per day, newest day first; of two for one day, the one written last.
public func letterPages(_ letters: [DailyLetter]) -> [DailyLetter] {
    let sorted = letters.sorted { lhs, rhs in
        if lhs.day != rhs.day { return lhs.day > rhs.day }
        return (lhs.writtenAtMillis ?? .min) > (rhs.writtenAtMillis ?? .min)
    }
    var seen: Set<LocalDay> = []
    return sorted.filter { seen.insert($0.day).inserted }
}

/// The letters to page through; with no real letter yet, the `sample` (debug builds only) when it is shown.
public func shownLetters(_ letters: [DailyLetter], sample: DailyLetter?) -> [DailyLetter] {
    let pages = letterPages(letters)
    if pages.isEmpty, let sample { return [sample] }
    return pages
}

/// When she was up this morning: the newest letter's wake-up time, only once today's letter has arrived.
public func morningUpAt(_ letters: [DailyLetter], nowMillis: Int64, timeZone: TimeZone) -> Int64? {
    guard let upAt = letterPages(letters).first?.upAtMillis,
          LocalDay(millis: upAt, timeZone: timeZone) == LocalDay(millis: nowMillis, timeZone: timeZone)
    else { return nil }
    return upAt
}

/// What VoiceOver says for the morning tag (the screen shows only the sun and the time).
public func morningDescription(_ wakeUpLabel: String) -> String {
    "Up at \(wakeUpLabel) this morning"
}

/// Pages are newest first: earlier letters lie at higher pages.
public func letterNav(page: Int, count: Int) -> LetterNav {
    LetterNav(hasEarlier: page < count - 1, hasLater: page >= 1 && page < count)
}

/// The page to show after a swipe or a chevron: one step, never past either end.
public func letterPage(after page: Int, earlier: Bool, count: Int) -> Int {
    guard count > 0 else { return 0 }
    return min(max(page + (earlier ? 1 : -1), 0), count - 1)
}
