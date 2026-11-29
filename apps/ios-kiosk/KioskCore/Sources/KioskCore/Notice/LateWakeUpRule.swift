import Foundation

/// Factual wording only: never implies health or safety (docs/decisions.md). Same as Android.
public let lateWakeUpMessage = "No movement has been noticed at home yet this morning."

private let lateWakeUpIdPrefix = "late-wake-up-"

/// A calendar day in a time zone, like `java.time.LocalDate`.
public struct LocalDate: Equatable, Hashable, Sendable, CustomStringConvertible {
    public let year: Int
    public let month: Int
    public let day: Int

    public init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    /// ISO 8601, e.g. "2026-11-07".
    public var description: String {
        let pad: (Int) -> String = { $0 < 10 ? "0\($0)" : "\($0)" }
        return "\(year)-\(pad(month))-\(pad(day))"
    }
}

/// A local time of day.
public struct LocalTime: Equatable, Sendable {
    public let hour: Int
    public let minute: Int

    public init(hour: Int, minute: Int = 0) {
        self.hour = hour
        self.minute = minute
    }
}

/// Local times of the late wake-up window. Debug builds use the same values.
public struct LateWakeUpConfig: Equatable, Sendable {
    /// Motion from this time on counts as "up this morning".
    public let windowStart: LocalTime
    /// If there was no motion since `windowStart` by this time, a notice is due.
    public let deadline: LocalTime

    public init(windowStart: LocalTime = LocalTime(hour: 4), deadline: LocalTime = LocalTime(hour: 9)) {
        self.windowStart = windowStart
        self.deadline = deadline
    }
}

/// One notice per local day; the fixed ID lets the rules deny a second create.
public func lateWakeUpNoticeId(_ date: LocalDate) -> String {
    lateWakeUpIdPrefix + date.description
}

/// The late wake-up rule (port of Android's `LateWakeUpRule`): a plain rule, not an AI
/// judgment. A day is evaluated only if watching started at or before that day's window
/// start (so the whole window was observed); a kiosk started later that morning skips the
/// day. Without any observed frame nothing is due.
public struct LateWakeUpRule: Sendable {
    private let config: LateWakeUpConfig
    private let timeZone: @Sendable () -> TimeZone

    public init(config: LateWakeUpConfig = LateWakeUpConfig(), timeZone: @escaping @Sendable () -> TimeZone = { .current }) {
        self.config = config
        self.timeZone = timeZone
    }

    /// The local date a notice is due for, or nil.
    public func dueDate(nowMillis: Int64, observingSinceMillis: Int64?, lastMotionAtMillis: Int64?, lastWrittenDate: LocalDate?) -> LocalDate? {
        guard let observing = observingSinceMillis else { return nil }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone()
        let now = Date(timeIntervalSince1970: Double(nowMillis) / 1_000)
        let parts = calendar.dateComponents([.year, .month, .day], from: now)
        guard let year = parts.year, let month = parts.month, let day = parts.day,
              let deadline = millis(of: config.deadline, on: now, calendar: calendar),
              let windowStart = millis(of: config.windowStart, on: now, calendar: calendar)
        else { return nil }
        let today = LocalDate(year: year, month: month, day: day)
        if nowMillis < deadline || lastWrittenDate == today || observing > windowStart { return nil }
        if let lastMotion = lastMotionAtMillis, lastMotion >= windowStart { return nil }
        return today
    }

    private func millis(of time: LocalTime, on day: Date, calendar: Calendar) -> Int64? {
        calendar.date(bySettingHour: time.hour, minute: time.minute, second: 0, of: day)
            .map { Int64(($0.timeIntervalSince1970 * 1_000).rounded()) }
    }
}
