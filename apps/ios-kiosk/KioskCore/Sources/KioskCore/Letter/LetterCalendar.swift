import Foundation

/*
 * The bits of `java.time` the daily letter needs (Android's `LocalDate.plusDays`,
 * `isAfter`, `LocalDate.parse`, `LocalTime` order, `atZone`), on the late wake-up rule's
 * `LocalDate` and `LocalTime`. Gregorian calendar; the time zone is passed in.
 */

extension LocalDate: Comparable {
    public static func < (lhs: LocalDate, rhs: LocalDate) -> Bool {
        (lhs.year, lhs.month, lhs.day) < (rhs.year, rhs.month, rhs.day)
    }

    /// This day `days` later (earlier when negative), like `plusDays`.
    public func adding(days: Int) -> LocalDate {
        let calendar = Self.utcCalendar
        guard let start = calendar.date(from: DateComponents(year: year, month: month, day: day)),
              let moved = calendar.date(byAdding: .day, value: days, to: start)
        else { return self }
        let parts = calendar.dateComponents([.year, .month, .day], from: moved)
        return LocalDate(year: parts.year ?? year, month: parts.month ?? month, day: parts.day ?? day)
    }

    /// An ISO date ("2026-11-29"), strictly (`LocalDate.parse`): a real day of a real month; nil otherwise.
    public static func parse(_ text: String) -> LocalDate? {
        let parts = text.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 3, parts[0].count == 4, parts[1].count == 2, parts[2].count == 2,
              parts.allSatisfy({ $0.allSatisfy(\.isASCIIDigit) }),
              let year = Int(parts[0]), let month = Int(parts[1]), let day = Int(parts[2]),
              (1...12).contains(month), (1...daysIn(month: month, year: year)).contains(day)
        else { return nil }
        return LocalDate(year: year, month: month, day: day)
    }

    /// The local date of `millis` in `timeZone`, and its local time to the minute (enough to
    /// compare with the letter's whole-minute times).
    static func of(millis: Int64, in timeZone: TimeZone) -> (date: LocalDate, time: LocalTime) {
        let parts = calendar(timeZone).dateComponents([.year, .month, .day, .hour, .minute], from: dateOf(millis))
        return (
            LocalDate(year: parts.year ?? 1970, month: parts.month ?? 1, day: parts.day ?? 1),
            LocalTime(hour: parts.hour ?? 0, minute: parts.minute ?? 0)
        )
    }

    /// Epoch milliseconds of `time` on this day in `timeZone` (a time a clock change skips
    /// is moved forward, as `atZone` does).
    func millis(at time: LocalTime, in timeZone: TimeZone) -> Int64 {
        let components = DateComponents(year: year, month: month, day: day, hour: time.hour, minute: time.minute)
        guard let date = Self.calendar(timeZone).date(from: components) else { return 0 }
        return Int64((date.timeIntervalSince1970 * 1_000).rounded())
    }

    static func calendar(_ timeZone: TimeZone) -> Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        return calendar
    }

    private static let utcCalendar = calendar(TimeZone(identifier: "UTC") ?? .gmt)

    private static func daysIn(month: Int, year: Int) -> Int {
        switch month {
        case 2: isLeap(year) ? 29 : 28
        case 4, 6, 9, 11: 30
        default: 31
        }
    }

    private static func isLeap(_ year: Int) -> Bool {
        (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
    }
}

extension LocalTime: Comparable {
    public static func < (lhs: LocalTime, rhs: LocalTime) -> Bool {
        (lhs.hour, lhs.minute) < (rhs.hour, rhs.minute)
    }
}

func dateOf(_ millis: Int64) -> Date {
    Date(timeIntervalSince1970: Double(millis) / 1_000)
}

private extension Character {
    var isASCIIDigit: Bool { isASCII && isWholeNumber }
}
