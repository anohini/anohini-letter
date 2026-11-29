import Foundation
import Testing
@testable import KioskCore

/// Port of Android's `LetterScheduleTest`.
@Suite("LetterSchedule")
struct LetterScheduleTests {
    private let day = letterDay
    private let schedule = LetterSchedule(config: LetterConfig(), timeZone: { letterZone })
    private let anyTime = LetterSchedule(config: LetterConfig(nightWriteFrom: nil, morningSendsNextDayOnly: false), timeZone: { letterZone })

    private func at(_ date: LocalDate, _ hour: Int, _ minute: Int = 0) -> Int64 { letterAt(date, hour, minute) }

    @Test("a day runs from 04:00 to 04:00 the next morning")
    func dayRuns() {
        #expect(schedule.dayOf(at(day, 4)) == day)
        #expect(schedule.dayOf(at(day, 15)) == day)
        #expect(schedule.dayOf(at(day, 23, 59)) == day)
        #expect(schedule.dayOf(at(day.adding(days: 1), 0, 30)) == day, "after midnight is still the day before")
        #expect(schedule.dayOf(at(day.adding(days: 1), 3, 59)) == day)
        #expect(schedule.dayOf(at(day.adding(days: 1), 4)) == day.adding(days: 1))
    }

    @Test("a night settled in the evening or after midnight writes the day's letter, once")
    func nightWrites() {
        #expect(schedule.nightWriteDay(settledAtMillis: at(day, 22), writtenDay: nil) == day)
        #expect(schedule.nightWriteDay(settledAtMillis: at(day, 19), writtenDay: nil) == day)
        #expect(schedule.nightWriteDay(settledAtMillis: at(day.adding(days: 1), 1), writtenDay: day.adding(days: -1)) == day)
        #expect(schedule.nightWriteDay(settledAtMillis: at(day.adding(days: 1), 1), writtenDay: day) == nil)
    }

    @Test("a darkness before 19:00 is not the end of the day")
    func beforeEvening() {
        #expect(schedule.nightWriteDay(settledAtMillis: at(day, 18, 59), writtenDay: nil) == nil)
        #expect(schedule.nightWriteDay(settledAtMillis: at(day, 14), writtenDay: nil) == nil)
        #expect(schedule.nightWriteDay(settledAtMillis: at(day.adding(days: 1), 4, 20), writtenDay: day) == nil, "dark again at dawn: no letter for the new day")
    }

    @Test("without the evening rule any settled darkness writes the day's letter")
    func withoutEveningRule() {
        #expect(anyTime.nightWriteDay(settledAtMillis: at(day, 10), writtenDay: nil) == day)
        #expect(anyTime.nightWriteDay(settledAtMillis: at(day, 10), writtenDay: day) == nil)
    }

    @Test("the latest write is due from 23:30 until the day ends, unless the day has its letter")
    func latestWrite() {
        #expect(schedule.latestWriteDue(nowMillis: at(day, 23, 29), writtenDay: nil) == nil)
        #expect(schedule.latestWriteDue(nowMillis: at(day, 23, 30), writtenDay: nil) == day)
        #expect(schedule.latestWriteDue(nowMillis: at(day.adding(days: 1), 2), writtenDay: day.adding(days: -1)) == day)
        #expect(schedule.latestWriteDue(nowMillis: at(day, 23, 45), writtenDay: day) == nil)
        #expect(schedule.latestWriteDue(nowMillis: at(day.adding(days: 1), 4), writtenDay: nil) == nil, "a new day starts at 04:00")
    }

    @Test("a latest write time after midnight belongs to the day before")
    func latestAfterMidnight() {
        let late = LetterSchedule(config: LetterConfig(latestWrite: LocalTime(hour: 1)), timeZone: { letterZone })
        #expect(late.latestWriteDue(nowMillis: at(day, 23, 30), writtenDay: nil) == nil)
        #expect(late.latestWriteDue(nowMillis: at(day.adding(days: 1), 1), writtenDay: nil) == day)
    }

    @Test("only the next day's morning sends the letter")
    func nextMorning() {
        #expect(schedule.morningSends(morningAtMillis: at(day.adding(days: 1), 6, 40), letterDay: day))
        #expect(schedule.morningSends(morningAtMillis: at(day.adding(days: 2), 7), letterDay: day))
        #expect(!schedule.morningSends(morningAtMillis: at(day.adding(days: 1), 3), letterDay: day), "a light in the small hours")
        #expect(!schedule.morningSends(morningAtMillis: at(day, 22), letterDay: day), "the lights on again the same evening")
        #expect(anyTime.morningSends(morningAtMillis: at(day, 22), letterDay: day))
    }

    @Test("an unsent letter is due at 09:00 the next day")
    func deadline() {
        #expect(!schedule.deadlinePassed(nowMillis: at(day, 23), letterDay: day))
        #expect(!schedule.deadlinePassed(nowMillis: at(day.adding(days: 1), 8, 59), letterDay: day))
        #expect(schedule.deadlinePassed(nowMillis: at(day.adding(days: 1), 9), letterDay: day))
        #expect(schedule.deadlinePassed(nowMillis: at(day.adding(days: 3), 7), letterDay: day))
    }

    @Test("dates step over months and years, compare in order, and parse strictly")
    func calendar() {
        #expect(LocalDate(year: 2026, month: 11, day: 30).adding(days: 1) == LocalDate(year: 2026, month: 12, day: 1))
        #expect(LocalDate(year: 2026, month: 12, day: 31).adding(days: 1) == LocalDate(year: 2027, month: 1, day: 1))
        #expect(LocalDate(year: 2028, month: 3, day: 1).adding(days: -1) == LocalDate(year: 2028, month: 2, day: 29))
        #expect(LocalDate(year: 2026, month: 11, day: 29) < LocalDate(year: 2026, month: 12, day: 1))
        #expect(LocalDate.parse("2026-11-29") == day)
        for broken in ["2026-13-40", "2026-02-29", "2026-1-05", "26-11-29", "2026-11-29x", "", "2026/11/29", "2026-11-+9"] {
            #expect(LocalDate.parse(broken) == nil, "\(broken)")
        }
        #expect(LocalDate.parse("2028-02-29") == LocalDate(year: 2028, month: 2, day: 29))
    }
}
