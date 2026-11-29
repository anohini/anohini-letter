import Foundation
import Testing
@testable import FamilyCore

@Suite("A home's detail")
struct DetailTests {
    private let now = tokyoMillis("2026-11-29", 15, 0)

    private func sent(_ day: String, on sentDay: String) -> DailyLetter {
        DailyLetter(id: day, day: LocalDay(day)!, text: "x", source: .onDevice, sentAtMillis: tokyoMillis(sentDay, 6, 40))
    }

    @Test("today's three newest notes stand out; the rest wait behind 'N more notes'")
    func moments() {
        let captions = (1...5).map { caption("c\($0)", tokyoMillis("2026-11-29", 7 + $0, 0)) } + [caption("y", tokyoMillis("2026-11-28", 22, 0))]
        let notes = todayNotes(captions, nowMillis: now, timeZone: tokyo)
        #expect(notes.moments.map(\.id) == ["c5", "c4", "c3"])
        #expect(notes.rest.map(\.id) == ["c2", "c1"])
        #expect(moreNotesLabel(notes.rest.count) == "2 more notes")
        #expect(moreNotesLabel(1) == "1 more note")
        #expect(moreNotesLabel(0) == nil)
        let few = todayNotes(Array(captions.prefix(2)), nowMillis: now, timeZone: tokyo)
        #expect(few.moments.count == 2)
        #expect(few.rest.isEmpty)
    }

    @Test("the letters to page through: today's first; before it arrives, the waiting page")
    func pages() {
        let today = sent("2026-11-28", on: "2026-11-29")
        let earlier = sent("2026-11-27", on: "2026-11-28")
        #expect(letterShelf(letters: [earlier, today], lettersLoaded: true, nowMillis: now, timeZone: tokyo) == [.letter(today), .letter(earlier)])
        #expect(letterShelf(letters: [earlier], lettersLoaded: true, nowMillis: now, timeZone: tokyo) == [.waiting, .letter(earlier)])
        #expect(letterShelf(letters: [], lettersLoaded: true, nowMillis: now, timeZone: tokyo) == [.waiting])
        #expect(letterShelf(letters: [], lettersLoaded: false, nowMillis: now, timeZone: tokyo).isEmpty)
        #expect(LetterPage.waiting.id != LetterPage.letter(today).id)
    }

    @Test("the pager names the day it turns to")
    func pagerLabels() {
        #expect(pageLabel(.letter(sent("2026-11-27", on: "2026-11-28"))) == "Nov 27")
        #expect(pageLabel(.waiting) == "Today")
    }

    @Test("page dots: newest at the right, at most five, following the page")
    func dots() {
        #expect(pageDots(page: 0, count: 1) == PageDots(count: 0, current: 0))
        #expect(pageDots(page: 0, count: 3) == PageDots(count: 3, current: 2))
        #expect(pageDots(page: 2, count: 3) == PageDots(count: 3, current: 0))
        #expect(pageDots(page: 0, count: 14) == PageDots(count: 5, current: 4))
        #expect(pageDots(page: 6, count: 14) == PageDots(count: 5, current: 2))
        #expect(pageDots(page: 13, count: 14) == PageDots(count: 5, current: 0))
        #expect(pageDots(page: 20, count: 3) == PageDots(count: 3, current: 0))
    }

    @Test("the postmark carries the letter's day")
    func postmarks() {
        #expect(postmark(LocalDay("2026-11-28")!) == Postmark(month: "NOV", day: "28"))
        #expect(postmark(LocalDay("2027-01-03")!) == Postmark(month: "JAN", day: "3"))
    }

    @Test("the frame: who sent the photo now on it")
    func frame() {
        #expect(frameNowLine(from: "Haruto", label: "Mom") == "Haruto \u{00B7} on Mom's frame now")
        #expect(frameNowLine(from: nil, label: "Mom") == "On Mom's frame now")
        #expect(frameNowLine(from: " ", label: "Grandparents") == "On Grandparents' frame now")
    }
}
