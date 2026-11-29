import Testing
@testable import KioskCore

/// Far longer than anything here waits for.
private let longEnough: Int64 = 3_600_000

/// Nihi is due this long after the first letter in these tests.
private let nihiDelay: Int64 = 300_000

/// Port of Android's `DailyLetterPostTest`: the daily letter goes out in the morning, and Ano
/// posts it once she is at her desk. The room's signals answer at once here (Android's flows
/// needed `runCurrent`), so a letter sent while she is free is posted on the spot.
@Suite("DailyLetterPost")
@MainActor
final class DailyLetterPostTests {
    private let director = AnoDirector()
    private let scheduler = FakeRoomScheduler()
    private var writing = false
    private var roomNight: RoomNight?
    private var keep: [RoomCancellable] = []
    private var state: AnoState { director.value }

    private var phaseIsNight: Bool { roomNight?.phase.value == .night }

    private func post(on director: AnoDirector? = nil) -> DailyLetterPost {
        let director = director ?? self.director
        let post = DailyLetterPost(
            director: director,
            allowed: { [unowned self] in
                mayPostDailyLetter($0, night: self.phaseIsNight, writing: self.writing, inRoomSequence: self.roomNight?.inSequence == true)
            },
            watching: roomNight.map { [$0.sequenceActive, $0.phase] } ?? []
        )
        post.run()
        return post
    }

    private func night(on director: AnoDirector? = nil, settled: @escaping (AnoState) -> Bool = isAtRestForNight) -> RoomNight {
        let director = director ?? self.director
        let (shown, subscription) = everyCutShown(director)
        keep.append(subscription)
        let night = RoomNight(director: director, scheduler: scheduler, shownCut: shown.id, settled: settled)
        roomNight = night
        return night
    }

    /// The player plays on until she rests, or until the posting has just started (the
    /// posting answers her rest at once); returns every clip played before, the current one first.
    @discardableResult
    private func playUntilRest() -> [String] {
        var played = [state.playing.name]
        var count = 0
        while !state.resting && count < 50 {
            director.finishClip()
            if postingStarted { break }
            if !state.resting { played.append(state.playing.name) }
            count += 1
        }
        return played
    }

    /// She has just been asked to post: she takes the pen, the posting planned after it.
    private var postingStarted: Bool {
        !state.resting && state.playing.name == "ano_d_to_r04" && state.plan.map(\.name) == [postLetterClipName]
    }

    private func expectPosting(_ comment: Comment? = nil) {
        #expect(state.playing.name == "ano_d_to_r04", "she takes the pen first")
        #expect(state.plan.map(\.name) == [postLetterClipName], comment)
    }

    @Test("resting at her desk by day, she posts the sent letter at once")
    func postsAtOnce() {
        let post = post()
        post.letterSent()
        expectPosting()
        #expect(!post.waiting.value)
        #expect(playUntilRest() == ["ano_d_to_r04", postLetterClipName])
        #expect(state.current == .idle)
    }

    @Test("no letter sent, no posting")
    func noLetter() {
        _ = post()
        scheduler.advance(by: longEnough)
        #expect(state.playing.name == "ano_idle")
        #expect(state.resting)
    }

    @Test("a letter sent at night waits for the morning, and she posts it after her walk-in and stretch")
    func waitsForMorning() {
        let night = night()
        let post = post()
        night.night()
        scheduler.advance(by: nightHoldMillis + 1)
        #expect(playUntilRest() == [nightClip.name])
        #expect(state.current == .nightEmpty)
        post.letterSent()
        scheduler.advance(by: longEnough)
        #expect(state.current == .nightEmpty, "not at night")
        #expect(post.waiting.value)
        night.morning()
        #expect(state.playing == morningClip)
        #expect(state.restingAtStart, "the empty morning room")
        scheduler.advance(by: morningEmptyMillis + 1)
        #expect(playUntilRest() == ["ano_r09_to_d", "ano_d_to_r06", "ano_r06_to_d"])
        expectPosting()
    }

    @Test("a letter sent the moment the room turns light waits for the morning sequence")
    func waitsForMorningSequence() {
        let night = night()
        let post = post()
        night.night()
        scheduler.advance(by: nightHoldMillis + 1)
        playUntilRest()
        night.morning()
        post.letterSent()
        #expect(post.waiting.value, "still waiting in the empty room")
        scheduler.advance(by: morningEmptyMillis + 1)
        #expect(state.target == .stretch)
        playUntilRest()
        expectPosting()
    }

    @Test("without the walk-in clip the morning's stretch still comes first")
    func withoutWalkIn() {
        let withoutWalkIn = AnoDirector(graph: anoClipGraph.onlyAvailable { $0 != morningClip.name })
        let night = night(on: withoutWalkIn, settled: { _ in true })
        let post = post(on: withoutWalkIn)
        night.morning()
        post.letterSent()
        #expect(withoutWalkIn.value.restingAtStart, "she rests at the desk, but the morning is under way")
        #expect(post.waiting.value)
        scheduler.advance(by: morningEmptyMillis + 1)
        #expect(withoutWalkIn.value.playing.name == "ano_d_to_r06")
    }

    @Test("while a note is being written she posts the daily letter after it")
    func afterNote() {
        let post = post()
        writing = true
        director.request(.writeLetter)
        playUntilRest()
        post.letterSent()
        #expect(state.current == .writeLetter)
        #expect(post.waiting.value)
        writing = false
        director.request(.idle)
        playUntilRest()
        expectPosting()
    }

    @Test("two letters sent before she could post make one posting")
    func onePosting() {
        let post = post()
        director.request(.tea)
        post.letterSent()
        post.letterSent()
        playUntilRest()
        director.request(.idle)
        playUntilRest()
        expectPosting()
        playUntilRest()
        scheduler.advance(by: longEnough)
        #expect(state.resting, "no second posting")
        #expect(state.playing.name == postLetterClipName)
    }

    @Test("the posted daily letter is a letter in the mailbox, and Nihi comes for it")
    func nihiComes() throws {
        let visit = try #require(NihiVisitClips.motion2(anoClipGraph))
        let nihi = NihiVisitRunner(
            director: director,
            clips: visit,
            allowed: { mayStartNihiVisit($0, night: false, writing: false) },
            scheduler: scheduler,
            nextDelay: { nihiDelay }
        )
        nihi.run()
        let post = post()
        post.letterSent()
        playUntilRest()
        let postedAt = scheduler.nowMillis
        #expect(nihi.mailbox.value == NihiMailbox(letters: 1, dueAtMillis: postedAt + nihiDelay))
        scheduler.advance(by: nihiDelay - 1)
        #expect(!visit.inProgress(state))
        scheduler.advance(by: 2)
        #expect(state.playing == visit.walkIn)
        nihi.cancel()
    }

    @Test("the posting waits like Nihi, and for the room's night or morning")
    func rule() {
        let resting = director.value
        #expect(mayPostDailyLetter(resting, night: false, writing: false, inRoomSequence: false))
        #expect(!mayPostDailyLetter(resting, night: true, writing: false, inRoomSequence: false))
        #expect(!mayPostDailyLetter(resting, night: false, writing: true, inRoomSequence: false))
        #expect(!mayPostDailyLetter(resting, night: false, writing: false, inRoomSequence: true))
        var waiting = resting
        waiting.deferred = [.tea]
        #expect(!mayPostDailyLetter(waiting, night: false, writing: false, inRoomSequence: false))
        director.request(.tea)
        #expect(!mayPostDailyLetter(director.value, night: false, writing: false, inRoomSequence: false), "on her way to the tea")
    }

    @Test("a cancelled posting posts nothing")
    func cancelled() {
        let post = post()
        post.cancel()
        post.letterSent()
        #expect(state.resting)
        #expect(state.playing.name == "ano_idle")
    }

    @Test("a sequence is under way from the call until her last request of it")
    func inSequence() {
        let night = night()
        #expect(!night.inSequence)
        night.night()
        #expect(night.inSequence)
        scheduler.advance(by: nightHoldMillis + 1)
        #expect(!night.inSequence, "she has been asked to leave")
        night.morning()
        #expect(night.inSequence)
        scheduler.advance(by: morningEmptyMillis + 1)
        #expect(!night.inSequence, "she has been asked to walk in and stretch")
        night.night()
        night.cancel()
        #expect(!night.inSequence, "a cancelled sequence is over")
    }
}
