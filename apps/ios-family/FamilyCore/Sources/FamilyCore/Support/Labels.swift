import Foundation

/*
 * Times and dates as the family app writes them. UI strings are English only, so these are
 * fixed English names and 24-hour times, never the phone's locale (Android pins Locale.US).
 */

private let shortMonths = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]
private let longMonths = [
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
]
private let weekdays = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"]

private func hourAndMinute(_ millis: Int64, _ timeZone: TimeZone) -> (hour: Int, minute: Int) {
    let parts = LocalDay.calendar(timeZone).dateComponents([.hour, .minute], from: Date(millis: millis))
    return (parts.hour ?? 0, parts.minute ?? 0)
}

/// 24-hour "HH:mm" in `timeZone` (a note's time).
public func timeLabel(_ millis: Int64, timeZone: TimeZone) -> String {
    let time = hourAndMinute(millis, timeZone)
    return String(format: "%02d:%02d", time.hour, time.minute)
}

/// "6:40": the wake-up time, 24-hour, without a leading zero.
public func wakeUpLabel(_ millis: Int64, timeZone: TimeZone) -> String {
    let time = hourAndMinute(millis, timeZone)
    return String(format: "%d:%02d", time.hour, time.minute)
}

/// "Nov 28": the date in the letter's corner.
public func letterDayLabel(_ day: LocalDay) -> String {
    "\(shortMonths[day.month - 1]) \(day.day)"
}

/// "Today", "Yesterday", else e.g. "Saturday, November 14" (with the year if not this year).
public func dayLabel(_ day: LocalDay, today: LocalDay) -> String {
    if day == today { return "Today" }
    if day == today.adding(days: -1) { return "Yesterday" }
    let base = "\(weekdays[day.weekdayIndex]), \(longMonths[day.month - 1]) \(day.day)"
    return day.year == today.year ? base : "\(base), \(day.year)"
}

extension LocalDay {
    /// 0 for Sunday ... 6 for Saturday.
    var weekdayIndex: Int {
        let utc = LocalDay.calendar(TimeZone(identifier: "UTC") ?? .current)
        let date = utc.date(from: DateComponents(year: year, month: month, day: day)) ?? Date(timeIntervalSince1970: 0)
        return utc.component(.weekday, from: date) - 1
    }
}
