import Testing
@testable import FamilyCore

@Suite("TODAY model")
struct TodayModelTests {
    private let now = tokyoMillis("2026-11-29", 15, 0)

    @Test("today's newest three notes stand out, the rest are folded, yesterday's are left out")
    func notes() {
        let captions = [
            caption("y", tokyoMillis("2026-11-28", 22, 0)),
            caption("a", tokyoMillis("2026-11-29", 8, 0)),
            caption("b", tokyoMillis("2026-11-29", 9, 0)),
            caption("c", tokyoMillis("2026-11-29", 10, 0)),
            caption("d", tokyoMillis("2026-11-29", 11, 0))
        ]
        let notes = todayNotes(captions, nowMillis: now, timeZone: tokyo)
        #expect(notes.moments.map(\.id) == ["d", "c", "b"])
        #expect(notes.rest.map(\.id) == ["a"])
        #expect(todayNotes([], nowMillis: now, timeZone: tokyo) == .none)
    }

    @Test("one letter per day, newest first; the later written wins a day")
    func pages() {
        let letters = [
            letter("2026-11-27"),
            letter("2026-11-28", text: "first", writtenAt: 1),
            letter("2026-11-28", text: "second", writtenAt: 2),
            letter("2026-11-26")
        ]
        #expect(letterPages(letters).map(\.text) == ["second", "A letter", "A letter"])
        #expect(letterPages(letters).map(\.day.description) == ["2026-11-28", "2026-11-27", "2026-11-26"])
    }

    @Test("the sample letter only stands in while there is no real letter")
    func sample() {
        let sample = sampleLetter(nowMillis: now, timeZone: tokyo)
        #expect(shownLetters([], sample: sample) == [sample])
        #expect(shownLetters([], sample: nil).isEmpty)
        #expect(shownLetters([letter("2026-11-28")], sample: sample).map(\.id) == ["2026-11-28"])
        #expect(sample.day == LocalDay("2026-11-28"))
        #expect(sample.upAtMillis.map { wakeUpLabel($0, timeZone: tokyo) } == "6:40")
        #expect(sample.text == sampleLetterText)
    }

    @Test("the wake-up time shows only once today's letter has arrived")
    func morning() {
        let upToday = tokyoMillis("2026-11-29", 6, 40)
        #expect(morningUpAt([letter("2026-11-28", upAt: upToday)], nowMillis: now, timeZone: tokyo) == upToday)
        let upYesterday = tokyoMillis("2026-11-28", 6, 40)
        #expect(morningUpAt([letter("2026-11-27", upAt: upYesterday)], nowMillis: now, timeZone: tokyo) == nil)
        #expect(morningUpAt([letter("2026-11-28")], nowMillis: now, timeZone: tokyo) == nil)
        #expect(morningUpAt([], nowMillis: now, timeZone: tokyo) == nil)
        #expect(morningDescription("6:40") == "Up at 6:40 this morning")
    }

    @Test("chevrons and swipes move one letter, never past the ends")
    func navigation() {
        #expect(letterNav(page: 0, count: 3) == LetterNav(hasEarlier: true, hasLater: false))
        #expect(letterNav(page: 1, count: 3) == LetterNav(hasEarlier: true, hasLater: true))
        #expect(letterNav(page: 2, count: 3) == LetterNav(hasEarlier: false, hasLater: true))
        #expect(letterNav(page: 0, count: 1) == LetterNav(hasEarlier: false, hasLater: false))
        #expect(letterPage(after: 0, earlier: true, count: 3) == 1)
        #expect(letterPage(after: 2, earlier: true, count: 3) == 2)
        #expect(letterPage(after: 0, earlier: false, count: 3) == 0)
        #expect(letterPage(after: 5, earlier: false, count: 0) == 0)
    }

    @Test("the letter's corner and signature")
    func words() {
        #expect(letterSignature == "— Ano")
        #expect(firstLetterText == "Ano's first letter comes tomorrow morning.")
    }
}
