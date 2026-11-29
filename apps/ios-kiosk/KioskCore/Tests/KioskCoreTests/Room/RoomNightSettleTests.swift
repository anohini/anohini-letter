import Testing
@testable import KioskCore

/// The night's cut waits (at most `nightSettleWaitMillis`) for her to come to rest when she
/// is in the middle of a motion, so the cut never jumps out of a walk or a carried frame.
@Suite("RoomNight settle")
struct RoomNightSettleTests {
    private let director = AnoDirector()
    private let scheduler = FakeRoomScheduler()
    private var state: AnoState { director.value }

    private func roomNight(
        busy: @escaping (AnoState) -> Bool = { _ in false },
        busyWaitMillis: Int64 = nightBusyWaitMillis
    ) -> (RoomNight, RoomCancellable) {
        let (every, subscription) = everyCutShown(director)
        let night = RoomNight(
            director: director,
            scheduler: scheduler,
            shownCut: every.id,
            busy: busy,
            busyWaitMillis: busyWaitMillis,
            settled: isAtRestForNight
        )
        return (night, subscription)
    }

    @Test("resting with nothing asked for is at rest; a motion, a plan or a pending request is not")
    func atRest() {
        #expect(isAtRestForNight(state))
        director.request(.tea)
        #expect(!isAtRestForNight(state), "walking to the tea")
        director.clipEnded()
        #expect(isAtRestForNight(state), "resting at the tea")
        director.request(.letterDone)
        #expect(!isAtRestForNight(state), "posting a letter is a plan")
    }

    @Test("resting on a cut's first frame is at rest")
    func atRestAfterCut() {
        director.cut(morningClip)
        #expect(isAtRestForNight(state))
    }

    @Test("a resting Ano cuts to the night at once")
    func restingCutsAtOnce() {
        let (night, keep) = roomNight()
        night.night()
        #expect(state.playing == nightClip)
        #expect(night.shownPhase.value == .night)
        keep.cancel()
    }

    @Test("mid-motion, the cut waits until she rests; the phase turns at once")
    func waitsForRest() {
        let (night, keep) = roomNight()
        director.request(.tea)
        night.night()
        #expect(night.phase.value == .night)
        #expect(night.shownPhase.value == .day)
        #expect(state.playing.name == "ano_d_to_r10")
        scheduler.advance(by: 4_000)
        #expect(state.playing.name == "ano_d_to_r10")
        director.clipEnded()
        #expect(state.playing == nightClip)
        #expect(night.shownPhase.value == .night)
        keep.cancel()
    }

    @Test("mid-motion, the cut comes anyway after the settle wait")
    func settleTimeout() {
        let (night, keep) = roomNight()
        director.request(.letterDone)
        night.night()
        scheduler.advance(by: nightSettleWaitMillis - 1)
        #expect(state.playing != nightClip)
        scheduler.advance(by: 2)
        #expect(state.playing == nightClip)
        keep.cancel()
    }

    @Test("the settle wait starts after the busy wait")
    func afterBusy() {
        let (night, keep) = roomNight(busy: { _ in true }, busyWaitMillis: 1_000)
        director.request(.tea)
        night.night()
        scheduler.advance(by: 1_001)
        #expect(state.playing.name == "ano_d_to_r10", "busy wait over, still walking")
        scheduler.advance(by: nightSettleWaitMillis - 2)
        #expect(state.playing.name == "ano_d_to_r10")
        scheduler.advance(by: 2)
        #expect(state.playing == nightClip)
        keep.cancel()
    }

    @Test("a morning during the wait cancels the night's cut")
    func morningCancels() {
        let (night, keep) = roomNight()
        director.request(.tea)
        night.night()
        night.morning()
        #expect(state.playing == morningClip)
        scheduler.advance(by: nightSettleWaitMillis + 1)
        #expect(state.playing != nightClip)
        #expect(night.phase.value == .day)
        keep.cancel()
    }
}
