/*
 * Ano's daily letter (docs/decisions.md, "The daily letter, written on the device at night
 * and sent in the morning"). Port of Android's `letter/LetterConfig.kt`; the same values.
 */

/// The room must stay dark this long after the night starts before Ano writes the day's
/// letter, so a short darkness (someone leaving the room for a moment) writes nothing.
/// Debug builds shorten it (`debugLetterDarkSettleMillis`).
public let letterDarkSettleMillis: Int64 = 10 * 60 * 1_000

/// Debug builds: the dark settle time (Android's debug `LETTER_DARK_SETTLE_MILLIS`).
public let debugLetterDarkSettleMillis: Int64 = 60 * 1_000

/// A darkness that settles before this local time is not the end of the day and writes no
/// letter (an afternoon with the lights off, dark again at dawn after a night-time light).
/// The night window of docs/experience.md section 5. Debug builds have none.
public let letterNightWriteFrom = LocalTime(hour: 19)

/// If the room has not gone dark by this local time, Ano writes the day's letter anyway.
public let letterLatestWrite = LocalTime(hour: 23, minute: 30)

/// How often the clock-based letter times (the latest write, the 09:00 send, retries) are checked.
public let letterCheckIntervalMillis: Int64 = 60_000

/// A letter that could not be written (every model failed) or sent is tried again after this long.
public let letterRetryMillis: Int64 = 10 * 60 * 1_000

/// Ano's daily letter (docs/decisions.md, "The daily letter, written on the device at night and sent in the morning").
public struct LetterConfig: Equatable, Sendable {
    public let darkSettleMillis: Int64
    /// A night settled before this local time writes nothing; nil: any time (debug builds).
    public let nightWriteFrom: LocalTime?
    public let latestWrite: LocalTime
    /// Only a morning on a later day than the letter's sends it, so a light in the small hours
    /// (or the lights on again the same evening) does not send it as "she is up". False: any
    /// morning (debug builds, so the light can be tried at any hour).
    public let morningSendsNextDayOnly: Bool
    /// A day runs from this local time to the same time the next day, so a letter written
    /// after midnight is still about the day before. The late wake-up window's start (04:00).
    public let dayStart: LocalTime
    /// A letter still waiting at this local time on the next day goes out anyway, even without
    /// a morning in the room. The late wake-up notice time (09:00); the notice stays as it is.
    public let sendDeadline: LocalTime

    public init(
        darkSettleMillis: Int64 = letterDarkSettleMillis,
        nightWriteFrom: LocalTime? = letterNightWriteFrom,
        latestWrite: LocalTime = letterLatestWrite,
        morningSendsNextDayOnly: Bool = true,
        dayStart: LocalTime = LateWakeUpConfig().windowStart,
        sendDeadline: LocalTime = LateWakeUpConfig().deadline
    ) {
        self.darkSettleMillis = darkSettleMillis
        self.nightWriteFrom = nightWriteFrom
        self.latestWrite = latestWrite
        self.morningSendsNextDayOnly = morningSendsNextDayOnly
        self.dayStart = dayStart
        self.sendDeadline = sendDeadline
    }

    /// Debug builds: a short dark settle, and no evening or next-morning rule, so the demo needs no night.
    public static let debug = LetterConfig(
        darkSettleMillis: debugLetterDarkSettleMillis,
        nightWriteFrom: nil,
        morningSendsNextDayOnly: false
    )
}
