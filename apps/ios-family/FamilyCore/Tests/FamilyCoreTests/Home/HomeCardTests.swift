import Foundation
import Testing
@testable import FamilyCore

@Suite("Home cards")
struct HomeCardTests {
    private let now = tokyoMillis("2026-11-29", 15, 0)
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")
    private let grandma = Home(householdId: "h3", label: "Grandma")

    private func sentToday(_ day: String = "2026-11-28", source: CaptionSource = .onDevice, upAt: Int64? = nil) -> DailyLetter {
        DailyLetter(
            id: day, day: LocalDay(day)!, text: "Teruko rested.", source: source,
            sentAtMillis: tokyoMillis("2026-11-29", 6, 41), upAtMillis: upAt
        )
    }

    @Test("(a) today's letter with Ano's picture: the picture, the sun tag, the letter's route")
    func picture() {
        let todays = sentToday(upAt: tokyoMillis("2026-11-29", 6, 40))
        let state = HomeFeedState().withLetters([letter("2026-11-27"), todays])
        let card = homeCard(home: mom, state: state, picturedDays: [LocalDay("2026-11-28")!], nowMillis: now, timeZone: tokyo)
        #expect(card.body == .picture(todays))
        #expect(card.letter == todays)
        #expect(card.upAtLabel == "6:40")
        #expect(card.stitch == .onDevice)
        #expect(card.notice == nil)
    }

    @Test("(b) today's letter without a picture (none drawn, or another day's): its first lines")
    func words() {
        let todays = sentToday(source: .inCloud)
        let state = HomeFeedState().withLetters([todays])
        let card = homeCard(home: dad, state: state, picturedDays: [LocalDay("2026-11-27")!], nowMillis: now, timeZone: tokyo)
        #expect(card.body == .words(todays))
        #expect(card.stitch == .inCloud)
        // Sent at the deadline without a morning seen: no sun tag.
        #expect(card.upAtLabel == nil)
    }

    @Test("(c) no letter yet today: waiting; before the letters are read: nothing")
    func waiting() {
        let yesterdays = DailyLetter(
            id: "2026-11-27", day: LocalDay("2026-11-27")!, text: "x", source: .inCloud,
            sentAtMillis: tokyoMillis("2026-11-28", 6, 30), upAtMillis: tokyoMillis("2026-11-28", 6, 30)
        )
        let early = homeCard(home: mom, state: HomeFeedState().withLetters([yesterdays]), picturedDays: [], nowMillis: now, timeZone: tokyo)
        #expect(early.body == .waiting)
        #expect(early.letter == nil)
        #expect(early.upAtLabel == nil)
        // Without a letter the stitch is Warm Gold.
        #expect(early.stitch == .onDevice)
        #expect(homeCard(home: mom, state: HomeFeedState().withLetters([]), picturedDays: [], nowMillis: now, timeZone: tokyo).body == .waiting)
        #expect(homeCard(home: mom, state: HomeFeedState(), picturedDays: [], nowMillis: now, timeZone: tokyo).body == .loading)
    }

    @Test("(d) a recent notice lies on the card; an old one does not")
    func noticed() {
        let state = HomeFeedState()
            .withLetters([])
            .withNotices([notice("old", tokyoMillis("2026-11-27", 9, 0)), notice("n", tokyoMillis("2026-11-29", 9, 0))])
        #expect(homeCard(home: dad, state: state, picturedDays: [], nowMillis: now, timeZone: tokyo).notice?.id == "n")
        let old = HomeFeedState().withNotices([notice("old", tokyoMillis("2026-11-27", 9, 0))])
        #expect(homeCard(home: dad, state: old, picturedDays: [], nowMillis: now, timeZone: tokyo).notice == nil)
    }

    @Test("today's letter: sent or up today; a letter without either counts from the morning after its day")
    func arrival() {
        #expect(todaysLetter([sentToday()], nowMillis: now, timeZone: tokyo) != nil)
        let upOnly = letter("2026-11-28", upAt: tokyoMillis("2026-11-29", 7, 0))
        #expect(todaysLetter([upOnly], nowMillis: now, timeZone: tokyo) == upOnly)
        let sentYesterday = DailyLetter(id: "d", day: LocalDay("2026-11-27")!, text: "x", source: .onDevice, sentAtMillis: tokyoMillis("2026-11-28", 6, 0))
        #expect(todaysLetter([sentYesterday], nowMillis: now, timeZone: tokyo) == nil)
        #expect(todaysLetter([letter("2026-11-28")], nowMillis: now, timeZone: tokyo) != nil)
        #expect(todaysLetter([letter("2026-11-27")], nowMillis: now, timeZone: tokyo) == nil)
        #expect(todaysLetter([], nowMillis: now, timeZone: tokyo) == nil)
        // Only the newest letter counts.
        #expect(todaysLetter([sentYesterday, letter("2026-11-26")], nowMillis: now, timeZone: tokyo) == nil)
    }

    @Test("a card with a notice comes first; otherwise the family's order")
    func order() {
        let noticed = HomeFeedState().withLetters([]).withNotices([notice("n", tokyoMillis("2026-11-29", 9, 0))])
        let states = ["h1": HomeFeedState().withLetters([]), "h2": noticed, "h3": noticed]
        let cards = homeCards(homes: HomeList([mom, dad, grandma]), states: states, picturedDays: [:], nowMillis: now, timeZone: tokyo)
        #expect(cards.map(\.id) == ["h2", "h3", "h1"])
        let quiet = homeCards(homes: HomeList([dad, mom]), states: [:], picturedDays: [:], nowMillis: now, timeZone: tokyo)
        #expect(quiet.map(\.id) == ["h2", "h1"])
        #expect(quiet.map(\.body) == [.loading, .loading])
    }

    @Test("pictures are looked up per home")
    func picturesPerHome() {
        let state = HomeFeedState().withLetters([sentToday()])
        let cards = homeCards(
            homes: HomeList([mom, dad]), states: ["h1": state, "h2": state],
            picturedDays: ["h2": [LocalDay("2026-11-28")!]], nowMillis: now, timeZone: tokyo
        )
        #expect(cards.map(\.body) == [.words(sentToday()), .picture(sentToday())])
    }

    @Test("the waiting line names the person; VoiceOver reads a card as one button")
    func spoken() {
        #expect(waitingText("Mom") == "Ano's letter comes\nwhen Mom is up.")
        let todays = sentToday(upAt: tokyoMillis("2026-11-29", 6, 40))
        let card = homeCard(home: mom, state: HomeFeedState().withLetters([todays]), picturedDays: [], nowMillis: now, timeZone: tokyo)
        #expect(homeCardSpoken(card) == "Mom, up at 6:40. Ano's letter about Nov 28, written on the home terminal")
        let cloud = homeCard(home: dad, state: HomeFeedState().withLetters([sentToday(source: .inCloud)]), picturedDays: [], nowMillis: now, timeZone: tokyo)
        #expect(homeCardSpoken(cloud) == "Dad. Ano's letter about Nov 28, written in the cloud")
        let waiting = homeCard(home: mom, state: HomeFeedState().withLetters([]), picturedDays: [], nowMillis: now, timeZone: tokyo)
        #expect(homeCardSpoken(waiting) == "Mom. Ano's letter comes when Mom is up.")
        #expect(homeCardSpoken(homeCard(home: mom, state: HomeFeedState(), picturedDays: [], nowMillis: now, timeZone: tokyo)) == "Mom")
    }

    @Test("the notice strip: the kiosk's line and when, without its full stop")
    func noticeStrip() {
        let today = notice("n", tokyoMillis("2026-11-29", 9, 0), "No movement seen yet this morning.")
        #expect(noticeLine(today, nowMillis: now, timeZone: tokyo) == "No movement seen yet this morning (9:00)")
        let yesterday = notice("n", tokyoMillis("2026-11-28", 21, 5), "Up in the night")
        #expect(noticeLine(yesterday, nowMillis: now, timeZone: tokyo) == "Up in the night (Yesterday, 21:05)")
        #expect(noticeSpoken(home: "Dad", notice: today, nowMillis: now, timeZone: tokyo) == "Notice for Dad: No movement seen yet this morning (9:00)")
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
        let photos = [SentPhoto(id: "p2", addedAtMillis: 2, jpeg: Data(), from: "Haruto"), SentPhoto(id: "p1", addedAtMillis: 1, jpeg: Data())]
        #expect(state.withPhotos(photos).latestPhoto?.id == "p2")
        #expect(state.withPhotos(photos).latestPhoto?.from == "Haruto")
        #expect(state.latestPhoto == nil)
    }
}
