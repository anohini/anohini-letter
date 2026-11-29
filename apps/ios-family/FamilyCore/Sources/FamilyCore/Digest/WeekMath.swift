import Foundation

/// One ISO week: the digest document ID and its start (Monday 00:00 local). Android: `digest/WeekMath.kt`.
public struct DigestWeek: Sendable, Equatable {
    public let id: String
    public let startMillis: Int64

    public init(id: String, startMillis: Int64) {
        self.id = id
        self.startMillis = startMillis
    }
}

/// An ISO-8601 calendar (weeks start on Monday, week 1 holds the first Thursday) in `timeZone`.
func isoCalendar(_ timeZone: TimeZone) -> Calendar {
    var calendar = Calendar(identifier: .iso8601)
    calendar.timeZone = timeZone
    return calendar
}

private let utc = TimeZone(identifier: "UTC") ?? .current

/// Noon UTC of `day`: a moment that lies on that day in the UTC calendar.
private func noonUTC(_ day: LocalDay) -> Date {
    Date(millis: day.millis(hour: 12, minute: 0, timeZone: utc))
}

/// ISO-8601 week ID such as "2026-W47" (week-based year, so 2027-01-01 is "2026-W53").
public func isoWeekId(_ day: LocalDay) -> String {
    let components = isoCalendar(utc).dateComponents([.yearForWeekOfYear, .weekOfYear], from: noonUTC(day))
    return String(format: "%04d-W%02d", components.yearForWeekOfYear ?? 0, components.weekOfYear ?? 0)
}

/// The Monday of the ISO week holding `day`.
public func mondayOf(_ day: LocalDay) -> LocalDay {
    // Gregorian weekday: Sunday 1 ... Saturday 7; days since Monday: Monday 0 ... Sunday 6.
    let weekday = LocalDay.calendar(utc).component(.weekday, from: noonUTC(day))
    return day.adding(days: -((weekday + 5) % 7))
}

/// The ISO week containing `nowMillis` on the local calendar of `timeZone`.
public func currentWeek(nowMillis: Int64, timeZone: TimeZone) -> DigestWeek {
    let today = LocalDay(millis: nowMillis, timeZone: timeZone)
    let monday = mondayOf(today)
    return DigestWeek(id: isoWeekId(today), startMillis: monday.millis(hour: 0, minute: 0, timeZone: timeZone))
}
