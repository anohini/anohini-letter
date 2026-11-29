import Foundation

/*
 * The weekly digest card, in the "All notes" fold: its states, calm copy, and the week in
 * its corner. Android: `TimelineParts.kt` (digest part) and `digestErrorMessage`.
 */

public let notEnoughNotesText = "Not enough notes yet this week."
public let writeDigestLabel = "Sum up this week"

public enum DigestCardState: Sendable, Equatable {
    case loading
    case ready(WeeklyDigest)
    /// No digest yet: offer to write one. `message` explains a previous attempt.
    case canWrite(message: String? = nil)
    case writing
    /// Could not even read whether a digest exists; offer a retry.
    case loadFailed(message: String)
}

/// Calm copy for a digest that could not be read or written.
public func digestErrorMessage(_ kind: RemoteErrorKind) -> String {
    switch kind {
    case .network: "Couldn't reach the cloud. Check your connection."
    case .denied, .notFound: "This phone can't open the summary now."
    case .other: "Couldn't write the summary. Try again soon."
    }
}

public extension DigestOutcome {
    var loadedCard: DigestCardState {
        switch self {
        case .ready(let digest): .ready(digest)
        case .missing: .canWrite()
        case .notEnoughNotes: .canWrite(message: notEnoughNotesText)
        case .failed(let kind): .loadFailed(message: digestErrorMessage(kind))
        }
    }

    var writtenCard: DigestCardState {
        switch self {
        case .ready(let digest): .ready(digest)
        case .missing: .canWrite()
        case .notEnoughNotes: .canWrite(message: notEnoughNotesText)
        case .failed(let kind): .canWrite(message: digestErrorMessage(kind))
        }
    }
}

private let daysAfterMonday = 6

/// The digest's week, Monday to Sunday, at the card's top: "Nov 23 \u{2013} 29", "Nov 30 \u{2013} Dec 6".
public func digestWeekLabel(weekStartMillis: Int64, timeZone: TimeZone) -> String {
    let monday = LocalDay(millis: weekStartMillis, timeZone: timeZone)
    let sunday = monday.adding(days: daysAfterMonday)
    let start = letterDayLabel(monday)
    return sunday.month == monday.month
        ? "\(start) \u{2013} \(sunday.day)"
        : "\(start) \u{2013} \(letterDayLabel(sunday))"
}
