import Foundation

/// The clock half of the daily letter (port of Android's `LetterSchedule`): which day a
/// moment belongs to, when the latest write is due, and when a waiting letter goes out
/// without a morning. Plain rules, no AI. The room's light (the night and the morning) is
/// followed by `DailyLetters`.
public struct LetterSchedule: Sendable {
    public let config: LetterConfig
    private let timeZone: @Sendable () -> TimeZone

    public init(config: LetterConfig = LetterConfig(), timeZone: @escaping @Sendable () -> TimeZone = { .current }) {
        self.config = config
        self.timeZone = timeZone
    }

    /// The day `millis` belongs to: its local date, or the day before until `LetterConfig.dayStart`.
    public func dayOf(_ millis: Int64) -> LocalDate {
        let local = LocalDate.of(millis: millis, in: timeZone())
        return local.time < config.dayStart ? local.date.adding(days: -1) : local.date
    }

    /// The day a night that settled at `settledAtMillis` writes the letter for (the day the
    /// settling belongs to, so a write retried after 04:00 is still for that day); nil when
    /// that day has its letter already, or the night settled before `LetterConfig.nightWriteFrom`.
    public func nightWriteDay(settledAtMillis: Int64, writtenDay: LocalDate?) -> LocalDate? {
        let day = dayOf(settledAtMillis)
        if day == writtenDay { return nil }
        guard let from = config.nightWriteFrom else { return day }
        return settledAtMillis >= dayMillis(day, at: from) ? day : nil
    }

    /// True when a morning (the room light again) at `morningAtMillis` sends the letter of `letterDay`.
    public func morningSends(morningAtMillis: Int64, letterDay: LocalDate) -> Bool {
        !config.morningSendsNextDayOnly || dayOf(morningAtMillis) > letterDay
    }

    /// The day whose letter is due at the latest time: from `LetterConfig.latestWrite` until
    /// the day ends, if that day has no letter yet. Nil otherwise.
    public func latestWriteDue(nowMillis: Int64, writtenDay: LocalDate?) -> LocalDate? {
        let day = dayOf(nowMillis)
        if day == writtenDay { return nil }
        return nowMillis >= dayMillis(day, at: config.latestWrite) ? day : nil
    }

    /// True once the letter of `letterDay` is past its send deadline (the next day's `LetterConfig.sendDeadline`).
    public func deadlinePassed(nowMillis: Int64, letterDay: LocalDate) -> Bool {
        nowMillis >= letterDay.adding(days: 1).millis(at: config.sendDeadline, in: timeZone())
    }

    /// `time` within `day`: a time before the day's start (after midnight) falls on the next date.
    private func dayMillis(_ day: LocalDate, at time: LocalTime) -> Int64 {
        let date = time < config.dayStart ? day.adding(days: 1) : day
        return date.millis(at: time, in: timeZone())
    }
}
