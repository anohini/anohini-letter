import Foundation
import os
import Testing
@testable import KioskCore

private let tokyo = TimeZone(identifier: "Asia/Tokyo")!

/// Epoch millis of a local time in Tokyo.
private func at(_ hour: Int, _ minute: Int = 0, day: Int = 17) -> Int64 {
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = tokyo
    let date = calendar.date(from: DateComponents(year: 2026, month: 11, day: day, hour: hour, minute: minute))!
    return Int64(date.timeIntervalSince1970 * 1_000)
}

private let today = LocalDate(year: 2026, month: 11, day: 17)
private let tomorrow = LocalDate(year: 2026, month: 11, day: 18)

@Suite("LateWakeUpRule")
struct LateWakeUpRuleTests {
    private let rule = LateWakeUpRule(timeZone: { tokyo })

    private func due(now: Int64, observingSince: Int64? = at(0, day: 16), lastMotion: Int64? = nil, lastWritten: LocalDate? = nil) -> LocalDate? {
        rule.dueDate(nowMillis: now, observingSinceMillis: observingSince, lastMotionAtMillis: lastMotion, lastWrittenDate: lastWritten)
    }

    @Test("nothing before the deadline; due at it without motion since the window start")
    func deadline() {
        #expect(due(now: at(8, 59)) == nil)
        #expect(due(now: at(9, 0)) == today)
        #expect(due(now: at(9, 0), lastMotion: at(3, 59)) == today)
    }

    @Test("motion after the window start (also after the deadline) prevents the notice")
    func motion() {
        #expect(due(now: at(9, 0), lastMotion: at(4, 0)) == nil)
        #expect(due(now: at(10, 1), lastMotion: at(10, 0)) == nil)
    }

    @Test("once per day; the next day is due again")
    func oncePerDay() {
        #expect(due(now: at(9, 1), lastWritten: today) == nil)
        #expect(due(now: at(9, 0, day: 18), lastWritten: today) == tomorrow)
    }

    @Test("a kiosk started after the window start skips the day; at or before it is due")
    func observationCoverage() {
        #expect(due(now: at(9, 30), observingSince: at(9, 5)) == nil)
        #expect(due(now: at(9, 30), observingSince: at(9, 0)) == nil)
        #expect(due(now: at(9, 0), observingSince: at(6, 0)) == nil)
        #expect(due(now: at(9, 0), observingSince: at(4, 1)) == nil)
        #expect(due(now: at(9, 0), observingSince: at(4, 0)) == today)
        #expect(due(now: at(9, 0), observingSince: at(1, 30)) == today)
        #expect(due(now: at(9, 0, day: 18), observingSince: at(6, 0)) == tomorrow)
        #expect(due(now: at(9, 0), observingSince: nil) == nil)
    }

    @Test("the local date follows the time zone; a custom window is honoured")
    func zoneAndConfig() {
        let utc = LateWakeUpRule(timeZone: { TimeZone(identifier: "UTC")! })
        #expect(utc.dueDate(nowMillis: at(9, 0), observingSinceMillis: at(0, day: 16), lastMotionAtMillis: nil, lastWrittenDate: nil) == nil)
        let custom = LateWakeUpRule(config: LateWakeUpConfig(windowStart: LocalTime(hour: 5), deadline: LocalTime(hour: 10)), timeZone: { tokyo })
        #expect(custom.dueDate(nowMillis: at(9, 59), observingSinceMillis: at(0, day: 16), lastMotionAtMillis: nil, lastWrittenDate: nil) == nil)
        #expect(custom.dueDate(nowMillis: at(10, 0), observingSinceMillis: at(0, day: 16), lastMotionAtMillis: at(4, 30), lastWrittenDate: nil) == today)
    }

    @Test("the notice id is the local date")
    func noticeId() {
        #expect(lateWakeUpNoticeId(LocalDate(year: 2026, month: 11, day: 7)) == "late-wake-up-2026-11-07")
    }
}

final class FakeNoticeWriter: NoticeWriter {
    private let state = OSAllocatedUnfairLock(initialState: (written: [(String, AnomalyNotice)](), failuresLeft: 0))

    init(failures: Int = 0) {
        state.withLock { $0.failuresLeft = failures }
    }

    var written: [(String, AnomalyNotice)] { state.withLock { $0.written } }

    func write(householdId: String, notice: AnomalyNotice) async throws {
        let fail = state.withLock { current -> Bool in
            if current.failuresLeft > 0 {
                current.failuresLeft -= 1
                return true
            }
            current.written.append((householdId, notice))
            return false
        }
        if fail { throw TestFailure(message: "offline") }
    }
}

@Suite("LateWakeUpMonitor")
struct LateWakeUpMonitorTests {
    private func monitor(_ writer: FakeNoticeWriter, clock: ManualClock, motion: MotionSnapshot, failures: TierLog = TierLog()) -> LateWakeUpMonitor {
        LateWakeUpMonitor(
            rule: LateWakeUpRule(timeZone: { tokyo }),
            motion: { motion },
            writer: writer,
            clock: { clock.now },
            onFailure: { failures.record($0.localizedDescription) }
        )
    }

    @Test("writes one notice for the day once the deadline passes")
    func writesOnce() async {
        let clock = ManualClock(at(8, 58))
        let writer = FakeNoticeWriter()
        let check = monitor(writer, clock: clock, motion: MotionSnapshot(observingSinceMillis: at(0, day: 16), lastMotionAtMillis: nil))
        await check.checkOnce(householdId: "h1")
        #expect(writer.written.isEmpty)
        clock.advance(by: 120_000)
        await check.checkOnce(householdId: "h1")
        await check.checkOnce(householdId: "h1")
        #expect(writer.written.count == 1)
        let (household, notice) = writer.written[0]
        #expect(household == "h1")
        #expect(notice == AnomalyNotice(id: "late-wake-up-2026-11-17", detectedAtMillis: at(9, 0), kind: .lateWakeUp, message: lateWakeUpMessage))
    }

    @Test("motion in the morning means no notice")
    func noNotice() async {
        let clock = ManualClock(at(10, 0))
        let writer = FakeNoticeWriter()
        let check = monitor(writer, clock: clock, motion: MotionSnapshot(observingSinceMillis: at(0, day: 16), lastMotionAtMillis: at(7, 0)))
        await check.checkOnce(householdId: "h1")
        #expect(writer.written.isEmpty)
    }

    @Test("a failed write is reported and retried at the next check")
    func retries() async {
        let clock = ManualClock(at(9, 0))
        let writer = FakeNoticeWriter(failures: 1)
        let failures = TierLog()
        let check = monitor(writer, clock: clock, motion: MotionSnapshot(observingSinceMillis: at(0, day: 16), lastMotionAtMillis: nil), failures: failures)
        await check.checkOnce(householdId: "h1")
        #expect(writer.written.isEmpty)
        #expect(failures.names == ["offline"])
        await check.checkOnce(householdId: "h1")
        #expect(writer.written.count == 1)
    }

    @Test("run checks, sleeps the interval, and stops when cancelled")
    func runLoop() async {
        let sleeps = TierLog()
        let writer = FakeNoticeWriter()
        let monitor = LateWakeUpMonitor(
            rule: LateWakeUpRule(timeZone: { tokyo }),
            motion: { MotionSnapshot(observingSinceMillis: nil, lastMotionAtMillis: nil) },
            writer: writer,
            clock: { at(9, 0) },
            sleep: { millis in
                sleeps.record("\(millis)")
                throw CancellationError()
            }
        )
        await monitor.run(householdId: "h1")
        #expect(sleeps.names == ["60000"])
        #expect(writer.written.isEmpty)
    }
}
