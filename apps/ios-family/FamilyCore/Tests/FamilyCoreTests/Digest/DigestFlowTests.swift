import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `DigestFlowTest` and the card mapping in `TimelinePartsTest`.
@Suite("Digest flow")
struct DigestFlowTests {

    private let now = digestTokyoMillis(18, 12, 0)
    private var week: DigestWeek { currentWeek(nowMillis: now, timeZone: digestZone) }
    private let repository = FakeDigestRepository()
    private let writer = FakeDigestWriter()
    private var flow: DigestFlow {
        let now = self.now
        return DigestFlow(repository: repository, writer: writer, clock: { now }, timeZone: { digestZone })
    }
    private var caption: CaptionEntry {
        CaptionEntry(id: "c1", capturedAtMillis: week.startMillis + 3_600_000, text: "Someone seems to be up.", source: .onDevice)
    }

    @Test("load shows the stored digest of this week")
    func loadStored() async {
        let stored = WeeklyDigest(weekStartMillis: week.startMillis, summaryText: "A calm week.", captionCount: 12)
        repository.store(stored, householdId: "h1", weekId: "2026-W47")
        #expect(await flow.load(householdId: "h1") == .ready(stored))
    }

    @Test("load is per household")
    func loadPerHousehold() async {
        repository.store(WeeklyDigest(weekStartMillis: week.startMillis, summaryText: "Theirs.", captionCount: 1), householdId: "h2", weekId: "2026-W47")
        #expect(await flow.load(householdId: "h1") == .missing)
    }

    @Test("load reports a missing digest")
    func loadMissing() async {
        #expect(await flow.load(householdId: "h1") == .missing)
    }

    @Test("load failure is reported with its kind")
    func loadFailure() async {
        repository.findFailure = RemoteFailure(.network)
        #expect(await flow.load(householdId: "h1") == .failed(.network))
    }

    @Test("with no notes the model is never called")
    func noNotes() async {
        #expect(await flow.write(householdId: "h1") == .notEnoughNotes)
        #expect(writer.prompts.isEmpty)
        #expect(repository.created.isEmpty)
    }

    @Test("writing reads this week's notes, asks the model, and saves the digest")
    func writes() async {
        repository.captions = [caption]
        writer.reply = "  The home seems to have woken early most days. "
        let outcome = await flow.write(householdId: "h1")
        let expected = WeeklyDigest(weekStartMillis: week.startMillis, summaryText: "The home seems to have woken early most days.", captionCount: 1)
        #expect(outcome == .ready(expected))
        #expect(repository.captionQueries == [week.startMillis])
        #expect(writer.prompts.count == 1)
        #expect(writer.prompts.first?.contains("Someone seems to be up.") == true)
        #expect(repository.created.count == 1)
        #expect(repository.created.first?.0 == "h1")
        #expect(repository.created.first?.1 == "2026-W47")
        #expect(repository.created.first?.2 == expected)
    }

    @Test("an empty model reply is a failure and nothing is saved")
    func emptyReply() async {
        repository.captions = [caption]
        writer.reply = " "
        #expect(await flow.write(householdId: "h1") == .failed(.other))
        #expect(repository.created.isEmpty)
    }

    @Test("a model error is a failure")
    func modelError() async {
        repository.captions = [caption]
        writer.failure = URLError(.notConnectedToInternet)
        #expect(await flow.write(householdId: "h1") == .failed(.network))
    }

    @Test("if another phone wrote it first, that digest is shown")
    func firstWriterWins() async {
        repository.captions = [caption]
        let theirs = WeeklyDigest(weekStartMillis: week.startMillis, summaryText: "Their summary.", captionCount: 3)
        repository.createFailure = RemoteFailure(.denied)
        repository.digestAfterCreateFailure = theirs
        #expect(await flow.write(householdId: "h1") == .ready(theirs))
    }

    @Test("a denied save without an existing digest is a failure")
    func deniedNothingThere() async {
        repository.captions = [caption]
        repository.createFailure = RemoteFailure(.denied)
        #expect(await flow.write(householdId: "h1") == .failed(.denied))
        #expect(repository.digest("h1", "2026-W47") == nil)
    }

    @Test("loaded and written outcomes map to cards")
    func cards() {
        let digest = WeeklyDigest(weekStartMillis: 1, summaryText: "A calm week.", captionCount: 2)
        #expect(DigestOutcome.ready(digest).loadedCard == .ready(digest))
        #expect(DigestOutcome.missing.loadedCard == .canWrite())
        #expect(DigestOutcome.notEnoughNotes.loadedCard == .canWrite(message: notEnoughNotesText))
        #expect(DigestOutcome.failed(.network).loadedCard == .loadFailed(message: "Couldn't reach the cloud. Check your connection."))
        #expect(DigestOutcome.ready(digest).writtenCard == .ready(digest))
        #expect(DigestOutcome.notEnoughNotes.writtenCard == .canWrite(message: notEnoughNotesText))
        #expect(DigestOutcome.failed(.other).writtenCard == .canWrite(message: "Couldn't write the summary. Try again soon."))
        #expect(DigestOutcome.failed(.denied).writtenCard == .canWrite(message: "This phone can't open the summary now."))
    }
}
