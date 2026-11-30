import Foundation
import Testing
@testable import KioskCore

private let settle: Int64 = 10 * minuteMillis
private let retry: Int64 = 10 * minuteMillis

/// Port of Android's `DailyLettersTest`. Android runs the letters on virtual time; here the
/// clock is moved by hand and each minute's check is run as the run loop would
/// (`minutes`), then everything started meanwhile is awaited (`settled`).
@Suite("DailyLetters")
struct DailyLettersTests {
    private let day = letterDay
    private let store = MemoryLetterStore()
    private let author = FakeLetterAuthor()
    private let scenes = FakeSceneAuthor()
    private let outbox = FakeLetterOutbox()
    private let clock = ManualClock(letterAt(letterDay, 21))
    private let releaseConfig = LetterConfig(darkSettleMillis: settle)

    private func at(_ date: LocalDate, _ hour: Int, _ minute: Int = 0) -> Int64 { letterAt(date, hour, minute) }

    private func now() -> Int64 { clock.now }

    private func setTime(_ millis: Int64) { clock.advance(by: millis - clock.now) }

    private func letters(
        author: (any LetterAuthor)? = nil,
        outbox: (any LetterOutbox)?? = nil,
        config: LetterConfig? = nil,
        scenes: (any SceneAuthor)?? = nil,
        upAt: @escaping @Sendable (Int64) -> Int64 = { $0 }
    ) -> DailyLetters {
        let clock = self.clock
        return DailyLetters(
            store: store,
            author: author ?? self.author,
            scenes: scenes ?? self.scenes,
            outbox: outbox ?? self.outbox,
            schedule: LetterSchedule(config: config ?? releaseConfig, timeZone: { letterZone }),
            clock: { clock.now },
            upAt: upAt,
            checkIntervalMillis: minuteMillis,
            retryMillis: retry
        )
    }

    /// As `run` starts: the state is read and the first check made.
    private func running(_ letters: DailyLetters? = nil) async -> DailyLetters {
        let running = letters ?? self.letters()
        await running.start()
        await running.checkDue()
        await running.settled()
        return running
    }

    /// `count` minutes pass, with the run loop's check at each.
    private func minutes(_ count: Int64, _ letters: DailyLetters) async {
        for _ in 0..<count {
            clock.advance(by: minuteMillis)
            await letters.checkDue()
            await letters.settled()
        }
    }

    private func phase(_ phase: RoomPhase, _ letters: DailyLetters) async {
        await letters.phaseChanged(phase)
        await letters.settled()
    }

    private func entry(_ id: String, _ atMillis: Int64, _ text: String = "Someone seems to be reading on the sofa.", source: CaptionSource = .onDevice) -> CaptionEntry {
        CaptionEntry(id: id, capturedAtMillis: atMillis, text: text, source: source)
    }

    private func pending() throws -> DailyLetter {
        try #require(store.saved.pending)
    }

    @Test("every note is kept on the device with its time and route")
    func keepsNotes() async {
        let letters = await running()
        await letters.keep(entry("a", at(day, 9), "Someone seems to be making tea."))
        await letters.keep(entry("b", at(day, 10), source: .inCloud))
        #expect(store.notesKept == [
            DayNote(id: "a", capturedAtMillis: at(day, 9), text: "Someone seems to be making tea.", source: .onDevice),
            DayNote(id: "b", capturedAtMillis: at(day, 10), text: "Someone seems to be reading on the sofa.", source: .inCloud)
        ])
        #expect(await letters.status.notes == 2)
    }

    @Test("once the room has been dark for the settle time, Ano writes the day's letter and deletes the notes")
    func writesAtNight() async throws {
        let letters = await running()
        await letters.keep(entry("a", at(day, 9)))
        await letters.keep(entry("b", at(day, 15)))
        await phase(.night, letters)
        await minutes(9, letters)
        #expect(author.calls.isEmpty, "not before the room has settled")
        await minutes(2, letters)
        #expect(author.calls.map { $0.map(\.id) } == [["a", "b"]])
        let pending = try pending()
        #expect(pending.day == day)
        #expect(pending.text == "A letter from 2 notes.")
        #expect(pending.source == .onDevice)
        #expect(pending.writtenAtMillis == at(day, 21, 10))
        #expect(pending.upAtMillis == nil)
        #expect(store.saved.writtenDay == day)
        #expect(store.notesKept.isEmpty)
        #expect(outbox.sent.isEmpty, "nothing leaves the kiosk at night")
        #expect(await letters.status.waitingDay == day)
    }

    @Test("a short darkness writes nothing")
    func shortDarkness() async {
        let letters = await running()
        await letters.keep(entry("a", at(day, 9)))
        await phase(.night, letters)
        await minutes(5, letters)
        await phase(.day, letters)
        await minutes(30, letters)
        #expect(author.calls.isEmpty)
        #expect(store.saved.pending == nil)
        #expect(store.notesKept.count == 1)
    }

    @Test("a day without notes gets the quiet letter, written on the device without a model")
    func quietDay() async throws {
        let letters = await running()
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(author.calls.isEmpty)
        let pending = try pending()
        #expect(pending.text == quietDayLetter)
        #expect(pending.source == .onDevice)
    }

    @Test("only the day's own notes go into its letter, and older ones are deleted too")
    func ownNotesOnly() async {
        let letters = await running()
        await letters.keep(entry("old", at(day.adding(days: -1), 20)))
        await letters.keep(entry("today", at(day, 11)))
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(author.calls.map { $0.map(\.id) } == [["today"]])
        #expect(store.notesKept.isEmpty)
    }

    @Test("a note written after the letter is kept for the next one")
    func lateNote() async {
        let letters = await running()
        await phase(.night, letters)
        await minutes(11, letters)
        await letters.keep(entry("late", now()))
        #expect(store.notesKept.map(\.id) == ["late"])
    }

    @Test("in the morning the letter goes out with the time the room turned light")
    func morningSend() async throws {
        let letters = await running()
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(await letters.sent == 0, "nothing delivered at night")
        setTime(at(day.adding(days: 1), 6, 40))
        await phase(.day, letters)
        let sent = try #require(outbox.sent.first)
        #expect(outbox.sent.count == 1)
        #expect(sent.day == day)
        #expect(sent.upAtMillis == at(day.adding(days: 1), 6, 40))
        #expect(store.saved.pending == nil)
        #expect(store.saved.lastSentDay == day)
        #expect(await letters.sent == 1, "Ano posts it in the room")
    }

    @Test("only a delivered letter counts as sent - a failed send counts once it goes out on the retry")
    func countsDelivered() async {
        let outbox = FakeLetterOutbox(failuresLeft: 1)
        let letters = await running(letters(outbox: outbox))
        #expect(await letters.sent == 0)
        await phase(.night, letters)
        await minutes(11, letters)
        await minutes(8 * 60, letters)
        await phase(.day, letters)
        #expect(outbox.sent.isEmpty)
        #expect(await letters.sent == 0)
        await minutes(11, letters)
        #expect(outbox.sent.count == 1)
        #expect(await letters.sent == 1)
        await minutes(60, letters)
        #expect(await letters.sent == 1, "one letter, one count")
    }

    @Test("a letter sent by an earlier run does not count")
    func earlierRun() async {
        store.saved = LetterState(lastSentDay: day.adding(days: -1))
        let letters = await running()
        await minutes(60, letters)
        #expect(await letters.sent == 0)
        #expect(await letters.status.sentDay == day.adding(days: -1))
    }

    @Test("a morning without a letter sends nothing")
    func morningWithoutLetter() async {
        let letters = await running()
        await phase(.night, letters)
        await minutes(2, letters)
        await phase(.day, letters)
        await minutes(1, letters)
        #expect(outbox.sent.isEmpty)
    }

    @Test("the lights on again the same evening send nothing, and a second night writes no second letter")
    func sameEvening() async throws {
        let letters = await running()
        await phase(.night, letters)
        await minutes(11, letters)
        let first = try pending()
        await phase(.day, letters)
        await minutes(30, letters)
        #expect(outbox.sent.isEmpty)
        await letters.keep(entry("evening", now()))
        await phase(.night, letters)
        await minutes(20, letters)
        #expect(store.saved.pending == first, "still the first letter")
        #expect(store.notesKept.map(\.id) == ["evening"])
    }

    @Test("a light in the small hours is not the letter's morning")
    func smallHours() async {
        let letters = await running()
        await phase(.night, letters)
        await minutes(11, letters)
        setTime(at(day.adding(days: 1), 3))
        await phase(.day, letters)
        await minutes(70, letters)
        #expect(outbox.sent.isEmpty)
        // 04:10: dark again until the morning.
        await phase(.night, letters)
        await minutes(30, letters)
        #expect(store.saved.pending?.day == day, "dark again at dawn writes no letter for the new day")
        #expect(store.saved.pending?.upAtMillis == nil)
        setTime(at(day.adding(days: 1), 6, 40))
        await phase(.day, letters)
        #expect(outbox.sent.map(\.upAtMillis) == [at(day.adding(days: 1), 6, 40)])
    }

    @Test("a darkness before 19:00 writes nothing, but the latest time still does")
    func beforeEvening() async {
        setTime(at(day, 17))
        let letters = await running()
        await phase(.night, letters)
        await minutes(60, letters)
        #expect(store.saved.pending == nil)
        await minutes((at(day, 23, 30) - now()) / minuteMillis, letters)
        #expect(store.saved.pending?.day == day)
    }

    @Test("without the guards (debug builds) any darkness writes and any morning sends")
    func withoutGuards() async {
        setTime(at(day, 10))
        let letters = await running(letters(config: LetterConfig(darkSettleMillis: settle, nightWriteFrom: nil, morningSendsNextDayOnly: false)))
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(store.saved.pending?.day == day)
        await phase(.day, letters)
        #expect(outbox.sent.map(\.upAtMillis) == [now()])
    }

    @Test("the debug config keeps the guards and settles in a minute")
    func debugConfig() {
        #expect(LetterConfig.debug == LetterConfig(darkSettleMillis: 60_000, nightWriteFrom: LocalTime(hour: 19), morningSendsNextDayOnly: true))
        #expect(LetterConfig() == LetterConfig(
            darkSettleMillis: 600_000,
            nightWriteFrom: LocalTime(hour: 19),
            latestWrite: LocalTime(hour: 23, minute: 30),
            morningSendsNextDayOnly: true,
            dayStart: LocalTime(hour: 4),
            sendDeadline: LocalTime(hour: 9)
        ))
    }

    @Test("a room that never goes dark gets its letter at the latest time, and it goes out at 09:00")
    func neverDark() async throws {
        setTime(at(day, 23, 0))
        let letters = await running()
        await letters.keep(entry("a", at(day, 14)))
        await minutes(29, letters)
        #expect(store.saved.pending == nil)
        await minutes(1, letters)
        #expect(store.saved.pending?.day == day)
        // Still lit at night and in the morning: no morning, so it goes out at the deadline.
        await minutes((at(day.adding(days: 1), 9) - now()) / minuteMillis - 1, letters)
        #expect(outbox.sent.isEmpty)
        await minutes(2, letters)
        let sent = try #require(outbox.sent.first)
        #expect(outbox.sent.count == 1)
        #expect(sent.day == day)
        #expect(sent.upAtMillis == nil, "no morning was seen")
    }

    @Test("a letter that could not be written is tried again later, with the notes kept")
    func writeRetry() async {
        let author = FakeLetterAuthor(failuresLeft: 1)
        let letters = await running(letters(author: author))
        await letters.keep(entry("a", at(day, 9)))
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(store.saved.pending == nil)
        #expect(store.notesKept.count == 1)
        #expect(await letters.status.error != nil)
        await minutes(5, letters)
        #expect(author.calls.count == 1)
        await minutes(6, letters)
        #expect(author.calls.count == 2)
        #expect(store.saved.pending?.day == day)
        #expect(await letters.status.error == nil)
    }

    @Test("a letter that could not be sent waits, keeps its morning, and goes out on the retry")
    func sendRetry() async {
        let outbox = FakeLetterOutbox(failuresLeft: 1)
        let letters = await running(letters(outbox: outbox))
        await phase(.night, letters)
        await minutes(11, letters)
        let morning = now() + 8 * 60 * minuteMillis
        await minutes(8 * 60, letters)
        await phase(.day, letters)
        #expect(outbox.sent.isEmpty)
        #expect(store.saved.pending?.upAtMillis == morning)
        await minutes(11, letters)
        #expect(outbox.sent.map(\.upAtMillis) == [morning])
        #expect(store.saved.pending == nil)
    }

    @Test("debug write now writes from today's notes, even when the day has its letter")
    func writeNow() async {
        setTime(at(day, 15))
        let letters = await running()
        await letters.keep(entry("a", at(day, 9)))
        store.saved = LetterState(writtenDay: day)
        await letters.writeNow()
        #expect(author.calls.map { $0.map(\.id) } == [["a"]])
        #expect(store.saved.pending?.day == day)
        #expect(store.notesKept.isEmpty)
    }

    @Test("debug send now sends the waiting letter as if the morning were now")
    func sendNow() async {
        setTime(at(day, 15))
        let letters = await running()
        await letters.writeNow()
        await minutes(3, letters)
        await letters.sendNow()
        #expect(outbox.sent.map(\.upAtMillis) == [now()])
        #expect(store.saved.pending == nil)
        #expect(await letters.status.sentDay == day)
        #expect(await letters.sent == 1)
    }

    @Test("debug send now without a letter sends nothing")
    func sendNowWithoutLetter() async {
        let letters = await running()
        #expect(await letters.sendNow() == false)
        #expect(outbox.sent.isEmpty)
    }

    @Test("without an outbox the letter is written and waits")
    func withoutOutbox() async {
        let letters = await running(letters(outbox: .some(nil)))
        await phase(.night, letters)
        await minutes(11, letters)
        await phase(.day, letters)
        await minutes(1, letters)
        #expect(store.saved.pending?.day == day)
    }

    @Test("the letter carries the scene written from its finished text, and sends it")
    func carriesScene() async {
        let letters = await running()
        await letters.keep(entry("a", at(day, 15)))
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(scenes.calls == ["A letter from 1 notes."])
        #expect(store.saved.pending?.scene == sofaScene)
        await letters.sendNow()
        #expect(outbox.sent.map(\.scene) == [sofaScene])
    }

    @Test("a letter without a scene is still written")
    func withoutScene() async throws {
        let letters = await running(letters(scenes: FakeSceneAuthor(scene: nil)))
        await letters.keep(entry("a", at(day, 15)))
        await letters.writeNow()
        let pending = try pending()
        #expect(pending.text == "A letter from 1 notes.")
        #expect(pending.scene == nil)
    }

    @Test("a scene that could not be written only costs the picture")
    func sceneFails() async throws {
        let letters = await running(letters(scenes: FakeSceneAuthor(fails: true)))
        await letters.keep(entry("a", at(day, 15)))
        await phase(.night, letters)
        await minutes(11, letters)
        let pending = try pending()
        #expect(pending.text == "A letter from 1 notes.")
        #expect(pending.scene == nil)
        #expect(await letters.status.error == nil)
        #expect(store.notesKept.isEmpty)
        await minutes(retry / minuteMillis + 1, letters)
        #expect(author.calls.count == 1, "the letter is not written again for the picture")
    }

    @Test("the quiet day gets no scene")
    func quietDayNoScene() async {
        let letters = await running()
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(store.saved.pending?.text == quietDayLetter)
        #expect(scenes.calls.isEmpty)
        #expect(store.saved.pending?.scene == nil)
    }

    @Test("a model letter that only says it was quiet gets no scene")
    func quietModelLetter() async {
        let letters = letters(author: QuietLetterAuthor())
        await letters.keep(entry("a", at(day, 15)))
        await letters.writeNow()
        #expect(scenes.calls.isEmpty)
        #expect(store.saved.pending?.scene == nil)
    }

    @Test("without a scene author letters carry no scene")
    func withoutSceneAuthor() async {
        let letters = await running(letters(scenes: .some(nil)))
        await letters.keep(entry("a", at(day, 15)))
        await letters.writeNow()
        #expect(store.saved.pending?.scene == nil)
    }

    @Test("a morning seen while the debug clock says 7:05 reports the debug clock's time")
    func debugClockMorning() async throws {
        setTime(at(day, 14))
        let debugClock = DebugClock.setTo(KioskCore.debugClockMorning, real: LocalDateTime(date: day, hour: 14, minute: 0))
        let config = LetterConfig(darkSettleMillis: settle, nightWriteFrom: nil, morningSendsNextDayOnly: false)
        let letters = await running(letters(config: config, upAt: { debugClock.atMillis($0, in: letterZone) }))
        await phase(.night, letters)
        await minutes(11, letters)
        #expect(store.saved.pending?.day == day)
        await phase(.day, letters)
        #expect(outbox.sent.map(\.upAtMillis) == [at(day, 7, 16)])
    }

    @Test("the rules keep the real time, whatever the debug clock says")
    func debugClockRules() async {
        let nextMorning = at(day.adding(days: 1), 7, 5)
        let letters = await running(letters(upAt: { _ in nextMorning }))
        await phase(.night, letters)
        await minutes(11, letters)
        await phase(.day, letters)
        #expect(outbox.sent.isEmpty, "a morning the same real day does not send")
        #expect(store.saved.pending?.upAtMillis == nil)
        #expect(await letters.sent == 0)
    }

    @Test("debug send now reports the debug clock's time too")
    func debugClockSendNow() async {
        setTime(at(day, 15))
        let debugClock = DebugClock.setTo(KioskCore.debugClockMorning, real: LocalDateTime(date: day, hour: 15, minute: 0))
        let letters = await running(letters(upAt: { debugClock.atMillis($0, in: letterZone) }))
        await letters.writeNow()
        await minutes(3, letters)
        await letters.sendNow()
        #expect(outbox.sent.map(\.upAtMillis) == [at(day, 7, 8)])
    }

    @Test("every change of the status and the count is reported in order")
    func progress() async {
        let letters = await running()
        await letters.keep(entry("a", at(day, 15)))
        await letters.writeNow()
        await letters.sendNow()
        var seen: [LetterProgress] = []
        for await update in letters.progress {
            seen.append(update)
            if update.sent == 1 { break }
        }
        #expect(seen.first == LetterProgress(status: LetterStatus(notes: 1), sent: 0))
        #expect(seen.contains(LetterProgress(status: LetterStatus(notes: 0, waitingDay: day, waitingSource: .onDevice), sent: 0)))
        #expect(seen.last == LetterProgress(status: LetterStatus(notes: 0, sentDay: day), sent: 1))
    }

    @Test("the run loop follows the room: a settled night writes, the morning sends")
    func runLoop() async throws {
        let (phases, feed) = AsyncStream.makeStream(of: RoomPhase.self)
        let sleeps = SleepGate()
        let clock = self.clock
        let letters = DailyLetters(
            store: store,
            author: author,
            outbox: outbox,
            schedule: LetterSchedule(config: LetterConfig(darkSettleMillis: settle, nightWriteFrom: nil, morningSendsNextDayOnly: false), timeZone: { letterZone }),
            clock: { clock.now },
            sleep: { millis in
                try await sleeps.sleep(millis)
                clock.advance(by: millis)
            }
        )
        let run = Task { await letters.run(phases: phases) }
        await letters.keep(entry("a", at(day, 15)))
        feed.yield(.night)
        // The settle wake-up (10 min) and the minute loop sleep; letting the settle one go writes.
        try await sleeps.release(settle)
        try await waitUntil { await letters.status.waitingDay == day }
        feed.yield(.day)
        try await waitUntil { await letters.sent == 1 }
        #expect(outbox.sent.map(\.day) == [day])
        run.cancel()
        await run.value
    }

    private func waitUntil(_ condition: () async -> Bool) async throws {
        for _ in 0..<500 {
            if await condition() { return }
            try await Task.sleep(for: .milliseconds(10))
        }
        Issue.record("condition never held")
    }
}

/// Sleeps that end only when the test releases them (by length), or when cancelled.
private actor SleepGate {
    private var waiting: [(id: Int, millis: Int64, continuation: CheckedContinuation<Void, any Error>)] = []
    private var nextId = 0

    func sleep(_ millis: Int64) async throws {
        nextId += 1
        let id = nextId
        try await withTaskCancellationHandler(
            operation: { try await self.park(id, millis) },
            onCancel: { Task { await self.cancel(id) } }
        )
    }

    private func park(_ id: Int, _ millis: Int64) async throws {
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, any Error>) in
            if Task.isCancelled {
                continuation.resume(throwing: CancellationError())
            } else {
                waiting.append((id, millis, continuation))
            }
        }
    }

    /// Lets every sleep of `millis` go, once one has started.
    func release(_ millis: Int64) async throws {
        for _ in 0..<500 {
            if waiting.contains(where: { $0.millis == millis }) { break }
            try await Task.sleep(for: .milliseconds(10))
        }
        let ready = waiting.filter { $0.millis == millis }
        waiting = waiting.filter { $0.millis != millis }
        ready.forEach { $0.continuation.resume() }
    }

    private func cancel(_ id: Int) {
        let cancelled = waiting.filter { $0.id == id }
        waiting = waiting.filter { $0.id != id }
        cancelled.forEach { $0.continuation.resume(throwing: CancellationError()) }
    }
}
