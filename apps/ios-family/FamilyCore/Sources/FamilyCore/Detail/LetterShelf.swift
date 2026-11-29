import Foundation

/*
 * A home's detail (tap a card on Home): today's letter on paper with its postmark, earlier
 * days behind it ("< Nov 27" and a swipe), "Call", today's newest moments with the rest
 * behind "N more notes", the photo on the frame now, and the weekly digest.
 */

/// One page of the letters on a detail, newest first.
public enum LetterPage: Equatable, Sendable, Identifiable {
    /// Today's letter has not come yet: the envelope and when it comes.
    case waiting
    case letter(DailyLetter)

    public var id: String {
        switch self {
        case .waiting: "waiting"
        case let .letter(letter): "letter-\(letter.id)"
        }
    }
}

/// The pages: today's letter first; before it arrives (once the letters are read), the
/// waiting page, then the earlier days. Nothing before the letters are read.
public func letterShelf(letters: [DailyLetter], lettersLoaded: Bool, nowMillis: Int64, timeZone: TimeZone) -> [LetterPage] {
    let pages = letterPages(letters).map(LetterPage.letter)
    guard lettersLoaded, todaysLetter(letters, nowMillis: nowMillis, timeZone: timeZone) == nil else { return pages }
    return [.waiting] + pages
}

/// The pager's words for the page it turns to: "Nov 27", or "Today" for the waiting page.
public func pageLabel(_ page: LetterPage) -> String {
    switch page {
    case .waiting: "Today"
    case let .letter(letter): letterDayLabel(letter.day)
    }
}

/// The dots under the letter: how many, and which one is the page shown (0 is the left).
public struct PageDots: Equatable, Sendable {
    public let count: Int
    public let current: Int

    public init(count: Int, current: Int) {
        self.count = count
        self.current = current
    }
}

/// Dots for `page` of `count`, the newest at the right: none for a single page, at most
/// `maxDots`, the window following the page shown.
public func pageDots(page: Int, count: Int, maxDots: Int = 5) -> PageDots {
    guard count > 1, maxDots > 0 else { return PageDots(count: 0, current: 0) }
    let page = min(max(page, 0), count - 1)
    let shown = min(count, maxDots)
    let start = min(max(page - (shown - 1) / 2, 0), count - shown)
    return PageDots(count: shown, current: shown - 1 - (page - start))
}

/// "2 more notes" under today's moments; nil when there are no more.
public func moreNotesLabel(_ count: Int) -> String? {
    switch count {
    case ..<1: nil
    case 1: "1 more note"
    default: "\(count) more notes"
    }
}

/// The letter's postmark: its day as "NOV" over "28".
public struct Postmark: Equatable, Sendable {
    public let month: String
    public let day: String

    public init(month: String, day: String) {
        self.month = month
        self.day = day
    }
}

public func postmark(_ day: LocalDay) -> Postmark {
    let parts = letterDayLabel(day).split(separator: " ")
    return Postmark(month: parts.first.map { $0.uppercased() } ?? "", day: String(day.day))
}

/// Under the photo on the frame now: who sent it, and whose frame.
public func frameNowLine(from: String?, label: String) -> String {
    let frame = "\(possessive(label)) frame now"
    guard let from = trimmedOrNil(from) else { return "On \(frame)" }
    return "\(from) \u{00B7} on \(frame)"
}
