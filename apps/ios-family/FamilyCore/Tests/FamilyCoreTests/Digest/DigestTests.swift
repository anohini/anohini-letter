import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `WeekMathTest` and the week label in `TimelinePartsTest`.
@Suite("Digest week")
struct DigestWeekTests {

    private func day(_ year: Int, _ month: Int, _ day: Int) -> LocalDay {
        LocalDay(year: year, month: month, day: day)!
    }

    @Test("ISO week id of a mid-year date")
    func midYear() {
        #expect(isoWeekId(day(2026, 11, 16)) == "2026-W47")
        #expect(isoWeekId(day(2026, 11, 22)) == "2026-W47")
        #expect(isoWeekId(day(2026, 11, 23)) == "2026-W48")
    }

    @Test("ISO week id uses the week-based year at year boundaries")
    func yearBoundaries() {
        #expect(isoWeekId(day(2027, 1, 1)) == "2026-W53")
        #expect(isoWeekId(day(2024, 12, 30)) == "2025-W01")
        #expect(isoWeekId(day(2026, 1, 1)) == "2026-W01")
    }

    @Test("week ids match the security rules pattern")
    func rulesPattern() throws {
        let pattern = try Regex("^[0-9]{4}-W[0-9]{2}$")
        #expect(isoWeekId(day(2026, 1, 5)).wholeMatch(of: pattern) != nil)
    }

    @Test("the current week starts on Monday 00:00 local")
    func currentWeekStart() {
        let week = currentWeek(nowMillis: digestTokyoMillis(18, 12, 0), timeZone: digestZone)
        #expect(week.id == "2026-W47")
        #expect(week.startMillis == digestTokyoMillis(16, 0, 0))
    }

    @Test("Sunday late night still belongs to the week that began on Monday")
    func sundayNight() {
        let week = currentWeek(nowMillis: digestTokyoMillis(22, 23, 59), timeZone: digestZone)
        #expect(week.id == "2026-W47")
        #expect(week.startMillis == digestTokyoMillis(16, 0, 0))
    }

    @Test("Monday just after midnight starts a new week")
    func mondayMidnight() {
        let week = currentWeek(nowMillis: digestTokyoMillis(23, 0, 0), timeZone: digestZone)
        #expect(week.id == "2026-W48")
        #expect(week.startMillis == digestTokyoMillis(23, 0, 0))
    }

    @Test("the same instant falls in the local week of each zone")
    func zoneMatters() {
        // Monday 00:30 in Tokyo is still Sunday in UTC.
        let instant = digestTokyoMillis(23, 0, 30)
        #expect(currentWeek(nowMillis: instant, timeZone: digestZone).id == "2026-W48")
        #expect(currentWeek(nowMillis: instant, timeZone: TimeZone(identifier: "UTC")!).id == "2026-W47")
    }

    @Test("Monday of a week across a year boundary")
    func mondayAcrossYear() {
        #expect(mondayOf(day(2027, 1, 1)) == day(2026, 12, 28))
        #expect(mondayOf(day(2026, 11, 16)) == day(2026, 11, 16))
        #expect(mondayOf(day(2026, 11, 22)) == day(2026, 11, 16))
    }

    @Test("the week label is Monday to Sunday, shortened within one month")
    func weekLabel() {
        #expect(digestWeekLabel(weekStartMillis: digestTokyoMillis(16, 0, 0), timeZone: digestZone) == "Nov 16 \u{2013} 22")
        #expect(digestWeekLabel(weekStartMillis: digestTokyoMillis(30, 0, 0), timeZone: digestZone) == "Nov 30 \u{2013} Dec 6")
        let newYear = LocalDay(year: 2026, month: 12, day: 28)!.millis(hour: 0, minute: 0, timeZone: digestZone)
        #expect(digestWeekLabel(weekStartMillis: newYear, timeZone: digestZone) == "Dec 28 \u{2013} Jan 3")
    }
}

/// The same cases as Android's `DigestPromptTest`.
@Suite("Digest prompt")
struct DigestPromptTests {

    private let weekStart = digestTokyoMillis(16, 0, 0)

    private func caption(_ id: String, _ millis: Int64, _ text: String = "Someone seems to be in the kitchen.") -> CaptionEntry {
        CaptionEntry(id: id, capturedAtMillis: millis, text: text, source: .onDevice)
    }

    @Test("only captions from this week up to now are selected, oldest first")
    func selectsThisWeek() {
        let captions = [
            caption("future", digestTokyoMillis(18, 13, 0)),
            caption("tue", digestTokyoMillis(17, 7, 0)),
            caption("last-week", digestTokyoMillis(15, 23, 59)),
            caption("mon", weekStart)
        ]
        let selected = selectDigestCaptions(captions, weekStartMillis: weekStart, nowMillis: digestTokyoMillis(18, 12, 0))
        #expect(selected.map(\.id) == ["mon", "tue"])
    }

    @Test("too many captions are thinned evenly across the week, keeping first and last")
    func thinned() {
        let captions = (0..<10).map { caption("c\($0)", weekStart + Int64($0) * 60_000) }
        let selected = selectDigestCaptions(captions, weekStartMillis: weekStart, nowMillis: digestTokyoMillis(22, 0, 0), maxCount: 4)
        #expect(selected.count == 4)
        #expect(selected.first?.id == "c0")
        #expect(selected.last?.id == "c9")
        #expect(selected.map(\.id) == ["c0", "c3", "c6", "c9"])
    }

    @Test("no captions selects nothing")
    func noCaptions() {
        #expect(selectDigestCaptions([], weekStartMillis: weekStart, nowMillis: digestTokyoMillis(20, 0, 0)).isEmpty)
    }

    @Test("prompt lists each note with weekday and time, one per line")
    func noteLines() {
        let prompt = buildDigestPrompt([
            caption("a", digestTokyoMillis(16, 7, 5), "Someone seems to be making breakfast."),
            caption("b", digestTokyoMillis(17, 21, 40), "The room seems quiet,\nlights on.")
        ], timeZone: digestZone)
        #expect(prompt.contains("Mon 07:05 - Someone seems to be making breakfast."))
        #expect(prompt.contains("Tue 21:40 - The room seems quiet, lights on."))
        #expect(prompt.contains("Notes this week: 2"))
    }

    @Test("the prompt is word for word Android's")
    func exactPrompt() {
        let prompt = buildDigestPrompt([caption("a", digestTokyoMillis(16, 7, 5))], timeZone: digestZone)
        let expected = """
            You write a short weekly summary for a family, based only on the notes below.
            Each note is one sentence a home terminal wrote about a moment in a living room.
            Rules:
            - Write in English, in 2 to 4 short sentences (under 80 words) of plain prose. No lists, no headings.
            - Give the overall rhythm, not a list of each moment.
            - Describe the rhythm of the week: when the home seemed active or quiet, and any notable changes between days.
            - Never assert. Use soft wording such as "seems" or "appears".
            - Never make medical, health, or safety judgments, and never give advice.
            - Never mention medical equipment, care facilities, hospitals, or illness, even if a note does.
            - Never guess names or ages, and do not describe what anyone looks like.
            - If the notes are sparse, say so gently.
            - Use only what the notes say. Do not invent events.

            Notes this week: 1
            There are only a few notes this week, so mention that the picture is partial.
            Mon 07:05 - Someone seems to be in the kitchen.
            """
        #expect(prompt == expected)
    }

    @Test("prompt carries the safety and tone rules")
    func rules() {
        let prompt = buildDigestPrompt([caption("a", digestTokyoMillis(16, 7, 5))], timeZone: digestZone)
        for part in ["English", "2 to 4 short sentences", "\"seems\"", "medical", "names or ages", "care facilities"] {
            #expect(prompt.contains(part), "\(part)")
        }
    }

    @Test("few notes are pointed out in the prompt")
    func fewNotes() {
        #expect(buildDigestPrompt([caption("a", digestTokyoMillis(16, 7, 5))], timeZone: digestZone).contains("only a few notes"))
        let many = (0..<fewNotesThreshold).map { caption("c\($0)", digestTokyoMillis(16, 8, $0)) }
        #expect(!buildDigestPrompt(many, timeZone: digestZone).contains("only a few notes"))
    }

    @Test("summary is trimmed and capped at 2000 characters")
    func summaryCleaned() {
        #expect(cleanDigestSummary("  A calm week. \n") == "A calm week.")
        #expect(cleanDigestSummary(String(repeating: "a", count: 2500))?.count == maxSummaryLength)
        #expect(cleanDigestSummary("   ") == nil)
        #expect(cleanDigestSummary(nil) == nil)
    }

    @Test("the cap never splits a character")
    func capKeepsCharacters() {
        let capped = cleanDigestSummary("a" + String(repeating: "\u{1F600}", count: 1500))
        #expect((capped?.utf16.count ?? 0) <= maxSummaryLength)
        #expect(capped?.unicodeScalars.allSatisfy { $0 == "a" || $0 == "\u{1F600}" } == true)
    }
}

/// The same cases as Android's `DigestMappingTest`, plus the exact write keys.
@Suite("Digest mapping")
struct DigestMappingTests {

    private let valid: [String: Any] = [
        "summary": " The home seems calm. ",
        "weekStart": Date(timeIntervalSince1970: 1_763_218_800),
        "captionCount": NSNumber(value: 12),
        "source": "IN_CLOUD"
    ]

    private func with(_ key: String, _ value: Any) -> [String: Any] {
        valid.merging([key: value]) { _, new in new }
    }

    private func without(_ key: String) -> [String: Any] {
        valid.filter { $0.key != key }
    }

    @Test("a valid document becomes a digest")
    func validDigest() {
        #expect(digestOrNil(valid) == WeeklyDigest(weekStartMillis: 1_763_218_800_000, summaryText: "The home seems calm.", captionCount: 12))
    }

    @Test("weekStart must be a time")
    func weekStartType() {
        #expect(digestOrNil(with("weekStart", "Monday")) == nil)
    }

    @Test("missing summary or weekStart cannot be shown")
    func missing() {
        #expect(digestOrNil(without("summary")) == nil)
        #expect(digestOrNil(with("summary", "")) == nil)
        #expect(digestOrNil(without("weekStart")) == nil)
    }

    @Test("a missing or negative count reads as zero")
    func count() {
        #expect(digestOrNil(without("captionCount"))?.captionCount == 0)
        #expect(digestOrNil(with("captionCount", NSNumber(value: -3)))?.captionCount == 0)
    }

    @Test("the digest write carries exactly the rules' keys, always from the cloud")
    func write() {
        let digest = WeeklyDigest(weekStartMillis: 1, summaryText: "A calm week.", captionCount: 3)
        let doc = digestDocument(digest, weekStart: "WEEK", uid: "uid-1", serverTime: "SERVER")
        #expect(Set(doc.keys) == ["summary", "weekStart", "captionCount", "source", "createdAt", "createdBy"])
        #expect(doc["source"] as? String == "IN_CLOUD")
        #expect(doc["captionCount"] as? Int == 3)
        #expect(doc["createdBy"] as? String == "uid-1")
    }

    @Test("captions for the digest are read by the timeline's mapping, with their time")
    func caption() {
        let data: [String: Any] = ["text": " Someone seems to be up. ", "capturedAt": Date(timeIntervalSince1970: 10), "source": "ON_DEVICE"]
        #expect(captionEntryOrNil(id: "c1", data: data) == CaptionEntry(id: "c1", capturedAtMillis: 10_000, text: "Someone seems to be up.", source: .onDevice))
    }
}
