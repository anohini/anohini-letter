import Foundation
import Testing
@testable import FamilyCore

@Suite("Overview cards")
struct OverviewTests {
    private let now = tokyoMillis("2026-11-29", 15, 0)
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")

    @Test("a home with today's letter, a notice and notes")
    func fullCard() {
        let state = HomeFeedState()
            .withLetters([letter("2026-11-27"), letter("2026-11-28", text: "Teruko rested.", upAt: tokyoMillis("2026-11-29", 6, 40))])
            .withNotices([notice("old", tokyoMillis("2026-11-27", 9, 0)), notice("n", tokyoMillis("2026-11-29", 9, 0))])
            .withCaptions([caption("a", tokyoMillis("2026-11-29", 10, 0)), caption("b", tokyoMillis("2026-11-29", 12, 30), "Watering the plants.")])
        let card = homeCard(home: mom, state: state, nowMillis: now, timeZone: tokyo)
        #expect(card.home == mom)
        #expect(card.notice?.id == "n")
        #expect(card.hasNotice)
        #expect(card.upAtLabel == "6:40")
        #expect(card.latestLetter?.text == "Teruko rested.")
        #expect(card.latestMoment?.id == "b")
        #expect(homeCardSpoken(card, timeZone: tokyo) ==
            "Mom. Notice: No movement yet this morning.. Up at 6:40 this morning. Letter of Nov 28: Teruko rested.. 12:30, Watering the plants.")
    }

    @Test("before the letters are read: nothing; read and none: the placeholder")
    func previews() {
        #expect(homeCard(home: mom, state: HomeFeedState(), nowMillis: now, timeZone: tokyo).preview == .loading)
        let empty = homeCard(home: mom, state: HomeFeedState().withLetters([]), nowMillis: now, timeZone: tokyo)
        #expect(empty.preview == .none)
        #expect(empty.upAtLabel == nil)
        #expect(empty.notice == nil)
        #expect(empty.latestMoment == nil)
        #expect(empty.latestLetter == nil)
        #expect(homeCardSpoken(empty, timeZone: tokyo) == "Mom. No letter yet")
    }

    @Test("yesterday's letter shows, but no sun tag until today's arrives; yesterday's notes are not today's")
    func yesterday() {
        let state = HomeFeedState()
            .withLetters([letter("2026-11-27", upAt: tokyoMillis("2026-11-28", 6, 30))])
            .withCaptions([caption("y", tokyoMillis("2026-11-28", 20, 0))])
        let card = homeCard(home: mom, state: state, nowMillis: now, timeZone: tokyo)
        #expect(card.latestLetter?.day == LocalDay("2026-11-27"))
        #expect(card.upAtLabel == nil)
        #expect(card.latestMoment == nil)
    }

    @Test("one card per home in the family's order, even before anything is read")
    func order() {
        let cards = homeCards(homes: HomeList([dad, mom]), states: ["h1": HomeFeedState().withLetters([])], nowMillis: now, timeZone: tokyo)
        #expect(cards.map(\.id) == ["h2", "h1"])
        #expect(cards.map(\.preview) == [.loading, .none])
    }
}

@Suite("Home feed state")
struct HomeFeedStateTests {
    @Test("listener updates are copies; an error keeps the notes shown")
    func reducers() {
        let start = HomeFeedState()
        #expect(!start.captionsLoaded)
        let loaded = start.withCaptions([caption("a", 1)])
        #expect(loaded.captionsLoaded)
        #expect(start.captions.isEmpty)
        let broken = loaded.withCaptionError(.network)
        #expect(broken.captions.map(\.id) == ["a"])
        #expect(broken.errorMessage == "Can't reach home right now.")
        #expect(broken.withCaptions([]).errorMessage == nil)
    }

    @Test("letters, notices and photos")
    func others() {
        let state = HomeFeedState()
        #expect(state.lettersUnavailable().lettersLoaded)
        #expect(state.withLetters([letter("2026-11-28")]).letters.count == 1)
        #expect(state.withNotices([notice("n", 1)]).notices.count == 1)
        let photos = [SentPhoto(id: "p2", addedAtMillis: 2, jpeg: Data()), SentPhoto(id: "p1", addedAtMillis: 1, jpeg: Data())]
        #expect(state.withPhotos(photos).latestPhoto?.id == "p2")
        #expect(state.latestPhoto == nil)
    }
}
