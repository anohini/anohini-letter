import Foundation

/// The time of day debug "Clock: 7:05" sets the room's clock to (owner, 2026-11-29: filming a morning).
public let debugClockMorning = LocalTime(hour: 7, minute: 5)

/// `debugClockMorning` as the menu and the debug line name it: "7:05".
public let debugClockMorningLabel = "\(debugClockMorning.hour):" + (debugClockMorning.minute < 10 ? "0" : "") + "\(debugClockMorning.minute)"

/// A stored offset of a day or more is damaged (a set clock is always less than a day off).
private let minutesPerDay: Int64 = 24 * 60

/// Debug builds: what the room's felt clock shows, and the morning time Ano reports with the
/// daily letter (`DailyLetter.upAtMillis`); port of Android's `clock/DebugClock.kt`. Real
/// time (`real`, "Clock: now"), or real time shifted by whole minutes (`offsetMinutes`,
/// "Clock: 7:05"), so the shifted clock ticks with the real minute. Only the time of day is
/// shifted; the date stays the real day. Never the time of a note, a notice, a send, the day
/// boundary or any schedule rule. Release builds always use `real`.
public struct DebugClock: Equatable, Sendable {
    public let offsetMinutes: Int64?

    public init(offsetMinutes: Int64? = nil) {
        self.offsetMinutes = offsetMinutes
    }

    public static let real = DebugClock()

    /// Shifted ("Clock: 7:05"), not real time.
    public var isSet: Bool { offsetMinutes != nil }

    /// What the clock shows at the real time `real`: the real date, the time of day shifted (wrapping at midnight).
    public func at(_ real: LocalDateTime) -> LocalDateTime {
        guard let offsetMinutes else { return real }
        let minuteOfDay = Int64(real.hour * 60 + real.minute) + offsetMinutes
        let wrapped = Int(((minuteOfDay % minutesPerDay) + minutesPerDay) % minutesPerDay)
        return LocalDateTime(date: real.date, hour: wrapped / 60, minute: wrapped % 60, second: real.second, nanosecond: real.nanosecond)
    }

    /// `at` for the instant `realMillis`, read in `timeZone`.
    public func atMillis(_ realMillis: Int64, in timeZone: TimeZone) -> Int64 {
        guard isSet else { return realMillis }
        return at(LocalDateTime.of(millis: realMillis, in: timeZone)).millis(in: timeZone)
    }

    /// `at` for the felt clock's `Date` (the current zone by default).
    public func shown(_ real: Date, in timeZone: TimeZone = .current) -> Date {
        guard isSet else { return real }
        let realMillis = Int64((real.timeIntervalSince1970 * 1_000).rounded())
        return Date(timeIntervalSince1970: Double(atMillis(realMillis, in: timeZone)) / 1_000)
    }

    /// The other choice: real time again, or from real time `debugClockMorning` at the real time `real`.
    public func toggled(_ real: LocalDateTime) -> DebugClock {
        isSet ? .real : Self.setTo(debugClockMorning, real: real)
    }

    /// For the debug line: "clock now", or "clock 7:05 (-438 min)".
    public var debugText: String {
        guard let offsetMinutes else { return "clock now" }
        let sign = offsetMinutes >= 0 ? "+" : ""
        return "clock \(debugClockMorningLabel) (\(sign)\(offsetMinutes) min)"
    }

    /// The clock that shows `time` at the real time `real` (to the minute; the seconds run
    /// on), and then runs on with the real clock.
    public static func setTo(_ time: LocalTime, real: LocalDateTime) -> DebugClock {
        let from = Int64(real.hour * 60 + real.minute)
        return DebugClock(offsetMinutes: Int64(time.hour * 60 + time.minute) - from)
    }
}

/// A stored offset read back: `DebugClock.real` unless `offsetMinutes` was stored and is less
/// than a day, so a missing or damaged entry shows the real time, never a guess.
public func decodeDebugClock(_ offsetMinutes: Int64?) -> DebugClock {
    guard let offsetMinutes, offsetMinutes > -minutesPerDay, offsetMinutes < minutesPerDay else { return .real }
    return DebugClock(offsetMinutes: offsetMinutes)
}

/// Remembers the debug clock's choice on the device across restarts (debug builds only).
public protocol DebugClockStore: AnyObject {
    /// The choice from an earlier run; `DebugClock.real` if none.
    func load() -> DebugClock

    /// `clock` is the choice just made.
    func save(_ clock: DebugClock)
}

/// Debug builds: the debug clock's offset in `UserDefaults` (Android's `PrefsDebugClockStore`); real time removes it.
public final class UserDefaultsDebugClockStore: DebugClockStore {
    static let offsetKey = "debugClock.offsetMinutes"
    private let defaults: UserDefaults

    public init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func load() -> DebugClock {
        decodeDebugClock((defaults.object(forKey: Self.offsetKey) as? NSNumber)?.int64Value)
    }

    public func save(_ clock: DebugClock) {
        if let offset = clock.offsetMinutes {
            defaults.set(NSNumber(value: offset), forKey: Self.offsetKey)
        } else {
            defaults.removeObject(forKey: Self.offsetKey)
        }
    }
}
