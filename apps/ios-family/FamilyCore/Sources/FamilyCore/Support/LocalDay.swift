import Foundation

/// A calendar day (`yyyy-MM-dd`, local), as a letter's day and its document ID. Immutable,
/// ordered by date. Android's `LocalDate` where the family app uses it.
public struct LocalDay: Hashable, Comparable, Sendable, CustomStringConvertible {
    public let year: Int
    public let month: Int
    public let day: Int

    /// Only a real date: month 1-12 and a day that exists in that month.
    public init?(year: Int, month: Int, day: Int) {
        var components = DateComponents()
        components.year = year
        components.month = month
        components.day = day
        guard (1...12).contains(month), day >= 1, LocalDay.utc.date(from: components).map({
            LocalDay.utc.component(.day, from: $0) == day && LocalDay.utc.component(.month, from: $0) == month
        }) == true else { return nil }
        self.year = year
        self.month = month
        self.day = day
    }

    /// Strictly `yyyy-MM-dd` (surrounding spaces allowed), as the kiosk writes it.
    public init?(_ raw: String) {
        let parts = raw.trimmingCharacters(in: .whitespaces).split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 3, parts[0].count == 4, parts[1].count == 2, parts[2].count == 2,
              parts.allSatisfy({ $0.allSatisfy(\.isASCIIDigit) }),
              let year = Int(parts[0]), let month = Int(parts[1]), let day = Int(parts[2])
        else { return nil }
        self.init(year: year, month: month, day: day)
    }

    /// The local day of `millis` in `timeZone`.
    public init(millis: Int64, timeZone: TimeZone) {
        let calendar = LocalDay.calendar(timeZone)
        let date = Date(millis: millis)
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        // Components of a real date are always a valid day.
        self.year = parts.year ?? 1970
        self.month = parts.month ?? 1
        self.day = parts.day ?? 1
    }

    /// `yyyy-MM-dd`.
    public var description: String {
        String(format: "%04d-%02d-%02d", year, month, day)
    }

    /// The day `count` days later (earlier for a negative count).
    public func adding(days count: Int) -> LocalDay {
        let start = LocalDay.utc.date(from: DateComponents(year: year, month: month, day: day)) ?? Date(timeIntervalSince1970: 0)
        let moved = LocalDay.utc.date(byAdding: .day, value: count, to: start) ?? start
        let parts = LocalDay.utc.dateComponents([.year, .month, .day], from: moved)
        return LocalDay(year: parts.year ?? year, month: parts.month ?? month, day: parts.day ?? day) ?? self
    }

    /// Epoch millis of `hour:minute` on this day in `timeZone`.
    public func millis(hour: Int, minute: Int, timeZone: TimeZone) -> Int64 {
        let components = DateComponents(year: year, month: month, day: day, hour: hour, minute: minute)
        let date = LocalDay.calendar(timeZone).date(from: components) ?? Date(timeIntervalSince1970: 0)
        return date.millis
    }

    public static func < (lhs: LocalDay, rhs: LocalDay) -> Bool {
        (lhs.year, lhs.month, lhs.day) < (rhs.year, rhs.month, rhs.day)
    }

    /// A Gregorian calendar in `timeZone`.
    public static func calendar(_ timeZone: TimeZone) -> Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        return calendar
    }

    private static let utc = calendar(TimeZone(identifier: "UTC") ?? .current)
}

extension Character {
    /// 0-9 only (not other scripts' digits).
    var isASCIIDigit: Bool { ("0"..."9").contains(self) }
}

extension Date {
    /// From epoch milliseconds.
    public init(millis: Int64) {
        self.init(timeIntervalSince1970: Double(millis) / 1_000)
    }

    /// Epoch milliseconds, rounded down.
    public var millis: Int64 {
        Int64((timeIntervalSince1970 * 1_000).rounded(.down))
    }
}

/// Wall-clock epoch milliseconds (the phone's clock, like `System.currentTimeMillis`).
public func currentTimeMillis() -> Int64 {
    Date().millis
}
