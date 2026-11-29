import Foundation
import os
import Testing
@testable import KioskCore

private let tokyo = TimeZone(identifier: "Asia/Tokyo")!
private let today = LocalDate(year: 2026, month: 11, day: 29)

private func at(_ hour: Int, _ minute: Int, _ second: Int = 0, _ nanosecond: Int = 0, date: LocalDate = today) -> LocalDateTime {
    LocalDateTime(date: date, hour: hour, minute: minute, second: second, nanosecond: nanosecond)
}

private func millis(_ time: LocalDateTime) -> Int64 { time.millis(in: tokyo) }

/// The time of day only, as `toLocalTime()` with the seconds dropped where Android drops them.
private func timeOfDay(_ time: LocalDateTime, seconds: Bool = true) -> [Int] {
    seconds ? [time.hour, time.minute, time.second] : [time.hour, time.minute]
}

/// Port of Android's `DebugClockTest`.
@Suite("DebugClock")
struct DebugClockTests {

    @Test("real time shows the real time")
    func real() {
        #expect(!DebugClock.real.isSet)
        #expect(DebugClock.real.at(at(14, 23, 41)) == at(14, 23, 41))
        #expect(DebugClock.real.atMillis(millis(at(14, 23, 41)), in: tokyo) == millis(at(14, 23, 41)))
    }

    @Test("set to 7:05 it shows 7:05 at the moment of choosing, whatever the second")
    func setTo() {
        let chosenAt = at(14, 23, 41)
        let clock = DebugClock.setTo(debugClockMorning, real: chosenAt)
        #expect(clock.isSet)
        #expect(clock.offsetMinutes == -(7 * 60 + 18))
        #expect(timeOfDay(clock.at(chosenAt)) == [7, 5, 41])
    }

    @Test("it then ticks with the real minute, minute by minute")
    func ticks() {
        let clock = DebugClock.setTo(debugClockMorning, real: at(14, 23, 41))
        #expect(timeOfDay(clock.at(at(14, 23, 59, 999_000_000)), seconds: false) == [7, 5])
        #expect(timeOfDay(clock.at(at(14, 24))) == [7, 6, 0])
        #expect(timeOfDay(clock.at(at(14, 25, 30)), seconds: false) == [7, 7])
        #expect(timeOfDay(clock.at(at(15, 23))) == [8, 5, 0])
    }

    @Test("chosen before 7:05 it is set forward")
    func forward() {
        let clock = DebugClock.setTo(debugClockMorning, real: at(5, 0, 12))
        #expect(clock.offsetMinutes == 125)
        #expect(clock.at(at(5, 0, 12)) == at(7, 5, 12))
    }

    @Test("the date stays the real day, even past midnight")
    func sameDate() {
        let clock = DebugClock.setTo(debugClockMorning, real: at(14, 0))
        #expect(clock.at(at(14, 0)).date == today)
        let tomorrow = today.adding(days: 1)
        #expect(clock.at(at(0, 25, date: tomorrow)) == at(17, 30, date: tomorrow))
        let forward = DebugClock.setTo(debugClockMorning, real: at(5, 0))
        #expect(forward.at(at(22, 0)) == at(0, 5), "the time of day wraps, the date does not")
    }

    @Test("an instant is shifted the same way")
    func instant() {
        let clock = DebugClock.setTo(debugClockMorning, real: at(14, 23, 41))
        #expect(clock.atMillis(millis(at(14, 28, 2)), in: tokyo) == millis(at(7, 10, 2)))
        #expect(clock.atMillis(millis(at(14, 28, 2, 345_000_000)), in: tokyo) == millis(at(7, 10, 2, 345_000_000)), "to the millisecond")
    }

    @Test("toggling switches between real time and 7:05 set at the moment of toggling")
    func toggled() {
        let set = DebugClock.real.toggled(at(16, 40, 5))
        #expect(timeOfDay(set.at(at(16, 40))) == [7, 5, 0])
        #expect(set.toggled(at(16, 50)) == DebugClock.real)
    }

    @Test("the stored offset reads back, and a missing or damaged one is real time")
    func decode() {
        let clock = DebugClock.setTo(debugClockMorning, real: at(14, 23))
        #expect(decodeDebugClock(clock.offsetMinutes) == clock)
        #expect(decodeDebugClock(0) == DebugClock(offsetMinutes: 0))
        #expect(decodeDebugClock(1_439) == DebugClock(offsetMinutes: 1_439))
        #expect(decodeDebugClock(-1_439) == DebugClock(offsetMinutes: -1_439))
        #expect(decodeDebugClock(nil) == DebugClock.real)
        #expect(decodeDebugClock(1_440) == DebugClock.real)
        #expect(decodeDebugClock(-1_440) == DebugClock.real)
        #expect(decodeDebugClock(Int64.min) == DebugClock.real)
    }

    @Test("the debug line names the choice")
    func debugText() {
        #expect(DebugClock.real.debugText == "clock now")
        #expect(DebugClock.setTo(debugClockMorning, real: at(14, 23)).debugText == "clock 7:05 (-438 min)")
        #expect(DebugClock.setTo(debugClockMorning, real: at(5, 0)).debugText == "clock 7:05 (+125 min)")
    }

    @Test("the menu label names 7:05")
    func label() {
        #expect(debugClockMorningLabel == "7:05")
    }

    @Test("the felt clock's date is shifted the same way (iOS: a Date in the zone)")
    func shownDate() {
        let clock = DebugClock.setTo(debugClockMorning, real: at(14, 23, 41))
        let real = Date(timeIntervalSince1970: Double(millis(at(14, 30, 20))) / 1_000)
        let shown = clock.shown(real, in: tokyo)
        #expect(Int64((shown.timeIntervalSince1970 * 1_000).rounded()) == millis(at(7, 12, 20)))
        #expect(DebugClock.real.shown(real, in: tokyo) == real)
    }
}

/// A store in memory that counts its writes.
private final class MemoryClockStore: DebugClockStore, @unchecked Sendable {
    var saved: DebugClock
    private(set) var writes: [DebugClock] = []

    init(saved: DebugClock = .real) {
        self.saved = saved
    }

    func load() -> DebugClock { saved }

    func save(_ clock: DebugClock) {
        saved = clock
        writes.append(clock)
    }
}

/// Port of Android's `DebugClockSwitchTest`, plus the UserDefaults store (Android's `PrefsDebugClockStore`).
@Suite("DebugClockSwitch")
struct DebugClockSwitchTests {
    private let now = OSAllocatedUnfairLock(initialState: at(14, 23, 41))

    private func clockSwitch(_ store: (any DebugClockStore)?) -> DebugClockSwitch {
        let now = self.now
        return DebugClockSwitch(store: store, now: { now.withLock { $0 } }, timeZone: { tokyo })
    }

    @Test("it starts on what the store remembers, and starting writes nothing")
    func start() {
        let store = MemoryClockStore(saved: DebugClock(offsetMinutes: -438))
        #expect(clockSwitch(store).clock == DebugClock(offsetMinutes: -438))
        #expect(store.writes.isEmpty)
        #expect(clockSwitch(nil).clock == DebugClock.real)
    }

    @Test("a toggle sets 7:05 now, and is remembered for the next start")
    func toggle() {
        let store = MemoryClockStore()
        let clock = clockSwitch(store)
        #expect(clock.toggle() == DebugClock(offsetMinutes: -438))
        #expect(clock.clock == DebugClock(offsetMinutes: -438))
        #expect(store.writes == [DebugClock(offsetMinutes: -438)])
        #expect(clockSwitch(store).clock == DebugClock(offsetMinutes: -438), "a restart keeps it")
    }

    @Test("toggled again it is real time at once")
    func toggleBack() {
        let store = MemoryClockStore()
        let clock = clockSwitch(store)
        clock.toggle()
        now.withLock { $0 = at(14, 53, 41) }
        clock.toggle()
        #expect(clock.clock == DebugClock.real)
        #expect(store.saved == DebugClock.real)
    }

    @Test("the morning time follows the clock")
    func upAt() {
        let clock = clockSwitch(MemoryClockStore())
        let morning = millis(at(14, 40, 12))
        #expect(clock.upAtMillis(morning) == morning)
        clock.toggle()
        #expect(clock.upAtMillis(morning) == millis(at(7, 22, 12)))
    }

    @Test("the choice is remembered in user defaults; real time removes it")
    func userDefaults() throws {
        let suite = "clock-tests-\(UInt32.random(in: 0...UInt32.max))"
        let defaults = try #require(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = UserDefaultsDebugClockStore(defaults: defaults)
        #expect(store.load() == DebugClock.real, "never chosen")
        store.save(DebugClock(offsetMinutes: -438))
        #expect(UserDefaultsDebugClockStore(defaults: defaults).load() == DebugClock(offsetMinutes: -438))
        store.save(DebugClock.real)
        #expect(defaults.object(forKey: UserDefaultsDebugClockStore.offsetKey) == nil)
        #expect(store.load() == DebugClock.real)
        defaults.set(NSNumber(value: 5_000), forKey: UserDefaultsDebugClockStore.offsetKey)
        #expect(store.load() == DebugClock.real, "a damaged offset is real time")
    }
}
