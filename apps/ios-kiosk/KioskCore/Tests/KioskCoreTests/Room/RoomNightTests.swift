import Testing
@testable import KioskCore

/// Longer than any sequence.
private let longEnough: Int64 = 60_000

@Suite("RestTimer")
struct RestTimerTests {
    private let director = AnoDirector()
    private let scheduler = FakeRoomScheduler()

    @Test("rest intervals stay within the configured range")
    func intervals() {
        var random = SystemRandomNumberGenerator()
        for _ in 0..<1_000 {
            #expect((restMinMillis...restMaxMillis).contains(restIntervalMillis(using: &random)))
        }
    }

    @Test("the hold plays once the rest interval has passed")
    func holdPlays() {
        let timer = RestTimer(director: director, scheduler: scheduler) { 60_000 }
        timer.start()
        scheduler.advance(by: 59_999)
        #expect(director.value.resting)
        scheduler.advance(by: 1)
        #expect(!director.value.resting)
        #expect(director.value.playing.name == "ano_idle")
    }

    @Test("the timer starts over after every rest")
    func startsOver() {
        let timer = RestTimer(director: director, scheduler: scheduler) { 60_000 }
        timer.start()
        scheduler.advance(by: 60_001)
        director.clipEnded()
        scheduler.advance(by: 59_000)
        #expect(director.value.resting)
        scheduler.advance(by: 1_001)
        #expect(!director.value.resting)
    }

    @Test("a request during the rest cancels the pending hold")
    func requestCancels() {
        let timer = RestTimer(director: director, scheduler: scheduler) { 60_000 }
        timer.start()
        scheduler.advance(by: 30_000)
        director.request(.tea)
        scheduler.advance(by: 40_000)
        #expect(director.value.playing.name == "ano_d_to_r10")
    }

    @Test("a stopped timer plays nothing, and starts over when started again")
    func stopAndStart() {
        let timer = RestTimer(director: director, scheduler: scheduler) { 60_000 }
        timer.start()
        scheduler.advance(by: 30_000)
        timer.stop()
        scheduler.advance(by: 60_000)
        #expect(director.value.resting)
        timer.start()
        scheduler.advance(by: 59_999)
        #expect(director.value.resting)
        scheduler.advance(by: 1)
        #expect(!director.value.resting)
    }
}

@Suite("RoomNight")
struct RoomNightTests {
    private let director = AnoDirector()
    private let scheduler = FakeRoomScheduler()
    /// The cut the room's video shows, set by the tests that wait for it (`showCut`).
    private let shown = ShownCut()
    private var state: AnoState { director.value }

    /// The room's video shows every cut at once.
    private func roomNight() -> (RoomNight, RoomCancellable) {
        let (every, subscription) = everyCutShown(director)
        return (RoomNight(director: director, scheduler: scheduler, shownCut: every.id), subscription)
    }

    /// The room's video shows a cut when the test says so.
    private func roomNightShownByHand(busy: @escaping (AnoState) -> Bool = { _ in false }, busyWaitMillis: Int64 = nightBusyWaitMillis) -> RoomNight {
        RoomNight(director: director, scheduler: scheduler, shownCut: shown.id, busy: busy, busyWaitMillis: busyWaitMillis)
    }

    private func showCut() {
        shown.shown(state.cutId)
    }

    @Test("night cuts straight to her at the night desk, then she touches the lamp and leaves")
    func nightCut() {
        let (night, keep) = roomNight()
        night.night()
        #expect(state.playing == nightClip)
        #expect(state.restingAtStart)
        #expect(state.current == .dNight)
        scheduler.advance(by: nightHoldMillis - 1)
        #expect(state.resting, "still at the night desk")
        scheduler.advance(by: 2)
        #expect(!state.resting)
        #expect(state.playing == nightClip)
        #expect(state.target == .nightEmpty)
        #expect(night.phase.value == .night)
        keep.cancel()
    }

    @Test("morning cuts straight to the empty room, then she walks in and stretches")
    func morningCut() {
        let (night, keep) = roomNight()
        night.morning()
        #expect(state.playing == morningClip)
        #expect(state.current == .away)
        #expect(state.restingAtStart)
        scheduler.advance(by: morningEmptyMillis - 1)
        #expect(state.resting, "the empty room still shows")
        scheduler.advance(by: 2)
        #expect(state.playing.name == "ano_r09_to_d")
        #expect(!state.resting)
        #expect(state.target == .stretch)
        #expect(night.phase.value == .day)
        keep.cancel()
    }

    @Test("what the room shows turns on the first frame of the cut, not at the cut")
    func shownOnFirstFrame() {
        let night = roomNightShownByHand()
        night.night()
        #expect(state.playing == nightClip)
        #expect(night.shownPhase.value == .day, "the day picture is still on screen")
        scheduler.advance(by: 100)
        #expect(night.shownPhase.value == .day)
        showCut()
        #expect(night.shownPhase.value == .night)
        scheduler.advance(by: longEnough)
        night.morning()
        #expect(state.playing == morningClip)
        #expect(night.phase.value == .day)
        #expect(night.shownPhase.value == .night, "the night picture is still on screen")
        showCut()
        #expect(night.shownPhase.value == .day)
    }

    @Test("without the cut's first frame, what the room shows turns after the timeout")
    func shownTimeout() {
        let night = roomNightShownByHand()
        night.night()
        scheduler.advance(by: cutShownTimeoutMillis - 1)
        #expect(state.playing == nightClip)
        #expect(night.shownPhase.value == .day)
        scheduler.advance(by: 2)
        #expect(night.shownPhase.value == .night)
        scheduler.advance(by: longEnough)
        night.morning()
        scheduler.advance(by: cutShownTimeoutMillis - 1)
        #expect(night.shownPhase.value == .night)
        scheduler.advance(by: 2)
        #expect(night.shownPhase.value == .day)
    }

    @Test("her rest at the night desk counts from the moment the cut is on screen")
    func holdCountsFromShown() {
        let night = roomNightShownByHand()
        night.night()
        scheduler.advance(by: 100)
        showCut()
        scheduler.advance(by: nightHoldMillis - 1)
        #expect(state.resting, "still at the night desk")
        scheduler.advance(by: 2)
        #expect(!state.resting)
        #expect(state.target == .nightEmpty)
    }

    @Test("the phase turns at once, and the cut waits for the busy motion, at most the wait")
    func busyWait() {
        let night = roomNightShownByHand(busy: { _ in true }, busyWaitMillis: 1_000)
        night.night()
        #expect(night.phase.value == .night, "nothing new may start")
        #expect(night.shownPhase.value == .day, "the day room still shows")
        #expect(state.playing.name == "ano_idle")
        scheduler.advance(by: 1_001)
        #expect(state.playing == nightClip)
        #expect(night.shownPhase.value == .day, "cut, but not on screen yet")
        showCut()
        #expect(night.shownPhase.value == .night)
    }

    @Test("the cut comes once the busy motion is over")
    func busyEnds() {
        let night = roomNightShownByHand(busy: { $0.target == .tea })
        director.request(.tea)
        night.night()
        #expect(state.playing.name == "ano_d_to_r10")
        director.request(.idle)
        #expect(state.playing == nightClip)
    }

    @Test("a new sequence cancels the running one")
    func newSequenceCancels() {
        let (night, keep) = roomNight()
        night.night()
        scheduler.advance(by: nightHoldMillis / 2)
        night.morning()
        scheduler.advance(by: longEnough)
        #expect(state.playing == morningClip)
        #expect(state.target == .stretch)
        #expect(night.phase.value == .day)
        #expect(night.shownPhase.value == .day)
        keep.cancel()
    }

    @Test("the morning request does not override something else asked for meanwhile")
    func morningDoesNotOverride() {
        let (night, keep) = roomNight()
        night.morning()
        director.request(.tea)
        scheduler.advance(by: longEnough)
        #expect(state.target == .tea)
        keep.cancel()
    }

    @Test("the dark room starts the night and the light again ends it, by its changes only")
    func followsSignal() {
        let (night, keep) = roomNight()
        night.nightSignal(false)
        #expect(night.phase.value == .day)
        #expect(night.shownPhase.value == .day)
        #expect(state.playing.name == "ano_idle")
        night.nightSignal(true)
        #expect(night.phase.value == .night)
        #expect(night.shownPhase.value == .night)
        scheduler.advance(by: longEnough)
        night.nightSignal(true)
        #expect(state.target == .nightEmpty, "the same signal again changes nothing")
        night.nightSignal(false)
        #expect(night.phase.value == .day)
        #expect(night.shownPhase.value == .day)
        keep.cancel()
    }

    @Test("a start in a dark room is a change")
    func startDark() {
        let (night, keep) = roomNight()
        night.nightSignal(true)
        #expect(night.phase.value == .night)
        #expect(night.shownPhase.value == .night)
        keep.cancel()
    }

    @Test("a debug night in a bright room stays until the morning")
    func debugNight() {
        let (night, keep) = roomNight()
        night.nightSignal(false)
        night.night()
        scheduler.advance(by: longEnough)
        night.nightSignal(false)
        scheduler.advance(by: longEnough)
        #expect(night.phase.value == .night)
        #expect(night.shownPhase.value == .night)
        #expect(state.playing == nightClip)
        #expect(state.target == .nightEmpty)
        keep.cancel()
    }

    @Test("without the walk-in clip, morning cuts straight to her at the desk and she stretches")
    func morningWithoutWalkIn() {
        let withoutAway = AnoDirector(graph: anoClipGraph.onlyAvailable { $0 != morningClip.name })
        let (every, keep) = everyCutShown(withoutAway)
        let night = RoomNight(director: withoutAway, scheduler: scheduler, shownCut: every.id)
        night.morning()
        #expect(withoutAway.value.playing.name == "ano_idle")
        #expect(withoutAway.value.restingAtStart)
        #expect(night.shownPhase.value == .day)
        scheduler.advance(by: morningEmptyMillis + 1)
        #expect(withoutAway.value.target == .stretch)
        #expect(withoutAway.value.playing.name == "ano_d_to_r06")
        keep.cancel()
    }

    @Test("without the night clip, the room still turns to night at once")
    func nightWithoutClip() {
        let withoutNight = AnoDirector(graph: anoClipGraph.onlyAvailable { $0 != nightClip.name })
        let night = RoomNight(director: withoutNight, scheduler: scheduler, shownCut: shown.id)
        night.night()
        #expect(night.phase.value == .night)
        #expect(night.shownPhase.value == .night)
        #expect(withoutNight.value.playing.name == "ano_idle")
    }

    @Test("the wall follows what the room shows")
    func roomWallColour() {
        #expect(roomWall(night: false, hasNightClips: true) == RoomWall(rgb: roomWallRGB, dimmed: false))
        #expect(roomWall(night: false, hasNightClips: false) == RoomWall(rgb: roomWallRGB, dimmed: false))
        #expect(roomWall(night: true, hasNightClips: true) == RoomWall(rgb: roomNightWallRGB, dimmed: false))
        #expect(roomWall(night: true, hasNightClips: false) == RoomWall(rgb: roomWallRGB, dimmed: true))
    }
}
