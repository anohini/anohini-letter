import Foundation

/// A local date and time of day to the nanosecond (the bit of `java.time.LocalDateTime` the
/// debug clock needs), read from and turned back into epoch milliseconds in a time zone.
public struct LocalDateTime: Equatable, Sendable {
    public let date: LocalDate
    public let hour: Int
    public let minute: Int
    public let second: Int
    public let nanosecond: Int

    public init(date: LocalDate, hour: Int, minute: Int, second: Int = 0, nanosecond: Int = 0) {
        self.date = date
        self.hour = hour
        self.minute = minute
        self.second = second
        self.nanosecond = nanosecond
    }

    /// The local date and time of `millis` in `timeZone` (to the millisecond).
    public static func of(millis: Int64, in timeZone: TimeZone) -> LocalDateTime {
        let wholeSeconds = millis >= 0 ? millis / 1_000 : (millis - 999) / 1_000
        let subMillis = Int(millis - wholeSeconds * 1_000)
        let parts = LocalDate.calendar(timeZone).dateComponents(
            [.year, .month, .day, .hour, .minute, .second],
            from: Date(timeIntervalSince1970: Double(wholeSeconds))
        )
        return LocalDateTime(
            date: LocalDate(year: parts.year ?? 1970, month: parts.month ?? 1, day: parts.day ?? 1),
            hour: parts.hour ?? 0,
            minute: parts.minute ?? 0,
            second: parts.second ?? 0,
            nanosecond: subMillis * 1_000_000
        )
    }

    /// Epoch milliseconds of this local time in `timeZone` (a time a clock change skips is
    /// moved forward, as `atZone` does).
    public func millis(in timeZone: TimeZone) -> Int64 {
        let components = DateComponents(year: date.year, month: date.month, day: date.day, hour: hour, minute: minute, second: second)
        guard let start = LocalDate.calendar(timeZone).date(from: components) else { return 0 }
        return Int64(start.timeIntervalSince1970.rounded()) * 1_000 + Int64(nanosecond / 1_000_000)
    }
}
