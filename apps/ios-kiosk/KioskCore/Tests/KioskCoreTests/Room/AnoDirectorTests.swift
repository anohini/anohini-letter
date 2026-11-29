import Testing
@testable import KioskCore

@Suite("AnoDirector")
struct AnoDirectorTests {
    private let director = AnoDirector()
    private var state: AnoState { director.value }

    private func restAt(_ pose: AnoPose) {
        director.request(pose)
        director.playUntilRest()
    }

    @Test("starts resting at idle")
    func startsResting() {
        #expect(state.resting)
        #expect(state.playing.name == "ano_idle")
        #expect(state.next == nil)
        #expect(state.current == .idle)
        #expect(state.target == .idle)
        #expect(!state.isPending)
    }

    @Test("the rest timer plays the hold clip once, then she rests again")
    func restTimerHold() {
        director.restTimerFired()
        #expect(!state.resting)
        #expect(state.playing.name == "ano_idle")
        #expect(state.next == nil)
        #expect(!state.isPending)
        director.finishClip()
        #expect(state.resting)
        #expect(state.current == .idle)
    }

    @Test("the rest timer does nothing while a clip plays")
    func restTimerWhilePlaying() {
        director.request(.tea)
        let before = state
        director.restTimerFired()
        #expect(state == before)
    }

    @Test("a request while resting starts the route at once")
    func requestWhileResting() {
        director.request(.tea)
        #expect(!state.resting)
        #expect(state.playing.name == "ano_d_to_r10")
        #expect(state.next == nil)
        #expect(state.target == .tea)
        #expect(state.isPending)
    }

    @Test("she rests on a holdable pose once it is reached")
    func restsOnHoldable() {
        director.request(.tea)
        director.finishClip()
        #expect(state.resting)
        #expect(state.current == .tea)
        #expect(state.playing.name == "ano_d_to_r10")
        #expect(!state.isPending)
    }

    @Test("the rest timer at tea plays the tea hold")
    func teaHold() {
        restAt(.tea)
        director.restTimerFired()
        #expect(state.playing.name == "ano_r10_hold")
        director.finishClip()
        #expect(state.resting)
        #expect(state.current == .tea)
    }

    @Test("tea to nap returns to idle first, then rests at the nap")
    func teaToNap() {
        restAt(.tea)
        director.request(.nap)
        #expect(state.playing.name == "ano_r10_to_d")
        #expect(director.playUntilRest() == ["ano_d_to_r08"])
        #expect(state.current == .nap)
    }

    @Test("a request while a hold clip plays waits for the clip boundary")
    func requestDuringHold() {
        restAt(.tea)
        director.restTimerFired()
        director.request(.nap)
        #expect(state.playing.name == "ano_r10_hold")
        #expect(state.next?.name == "ano_r10_to_d")
    }

    @Test("a one-shot pose plays once, returns to idle, and rests there")
    func oneShot() {
        director.request(.stretch)
        #expect(state.playing.name == "ano_d_to_r06")
        #expect(state.target == .stretch)
        #expect(state.next?.name == "ano_r06_to_d")
        director.finishClip()
        #expect(state.target == .idle)
        #expect(state.next == nil)
        director.finishClip()
        #expect(state.resting)
        #expect(state.current == .idle)
    }

    @Test("a sent letter is posted from writing and she rests at idle")
    func letterPosted() {
        restAt(.writeLetter)
        director.request(.letterDone)
        #expect(state.playing.name == "ano_r04_post_to_d")
        #expect(state.target == .idle)
        #expect(director.playUntilRest().isEmpty)
        #expect(state.current == .idle)
    }

    @Test("a letter sent while she is still sitting down to write is posted after the writing clip")
    func letterAfterSittingDown() {
        director.request(.writeLetter)
        #expect(state.playing.name == "ano_d_to_r04")
        director.request(.letterDone)
        #expect(state.playing.name == "ano_d_to_r04")
        #expect(state.next?.name == "ano_r04_post_to_d")
        #expect(director.playUntilRest() == ["ano_r04_post_to_d"])
        #expect(state.current == .idle)
    }

    @Test("a letter sent during the writing hold is posted after it")
    func letterAfterHold() {
        restAt(.writeLetter)
        director.restTimerFired()
        #expect(state.playing.name == "ano_r04_hold")
        director.request(.letterDone)
        #expect(director.playUntilRest() == ["ano_r04_post_to_d"])
    }

    @Test("from idle the letter is written briefly and then posted")
    func letterFromIdle() {
        director.request(.letterDone)
        #expect(state.playing.name == "ano_d_to_r04")
        #expect(director.playUntilRest() == ["ano_r04_post_to_d"])
        #expect(state.current == .idle)
    }

    @Test("a kept note still puts the pen down")
    func keptNote() {
        restAt(.writeLetter)
        director.request(.idle)
        #expect(state.playing.name == "ano_r04_to_d")
    }

    @Test("without the posting clip a request for letter done is ignored")
    func noPostingClip() {
        let withoutPost = AnoDirector(graph: anoClipGraph.onlyAvailable { $0 != "ano_r04_post_to_d" })
        withoutPost.request(.letterDone)
        #expect(withoutPost.value.resting)
        #expect(withoutPost.value.target == .idle)
        #expect(withoutPost.value.deferred.isEmpty)
    }

    @Test("letter done is not in the menu")
    func letterDoneNotInMenu() {
        #expect(!director.reachablePoses().contains(.letterDone))
    }

    @Test("the latest request wins")
    func latestWins() {
        director.request(.tea)
        director.request(.nap)
        #expect(state.target == .nap)
        #expect(state.playing.name == "ano_d_to_r10")
        #expect(director.playUntilRest() == ["ano_r10_to_d", "ano_d_to_r08"])
    }

    @Test("a request back to the pose being left reroutes from where the clip ends")
    func reroute() {
        restAt(.tea)
        director.request(.nap)
        director.request(.tea)
        #expect(state.playing.name == "ano_r10_to_d")
        #expect(state.next?.name == "ano_d_to_r10")
    }

    @Test("requesting the resting pose, or idle at start, is a no-op")
    func noOps() {
        let atStart = state
        director.request(.idle)
        #expect(state == atStart)
        restAt(.tea)
        let before = state
        director.request(.tea)
        #expect(state == before)
    }

    @Test("a clip that ends with a clip queued starts the queued clip")
    func endWithQueued() {
        director.request(.tea)
        director.request(.nap)
        director.clipEnded()
        #expect(!state.resting)
        #expect(state.playing.name == "ano_r10_to_d")
    }

    @Test("advance follows the clip the player actually started")
    func advanceFollowsPlayer() {
        restAt(.tea)
        director.restTimerFired()
        director.request(.nap)
        director.advance(anoClipGraph.hold(of: .tea)!)
        #expect(state.playing.name == "ano_r10_hold")
        #expect(state.next?.name == "ano_r10_to_d")
    }

    @Test("the current pose is where the playing clip starts, or where she rests")
    func currentPose() {
        director.request(.nap)
        #expect(state.current == .idle)
        #expect(state.isPending)
        director.finishClip()
        #expect(state.current == .nap)
        #expect(!state.isPending)
    }

    @Test("while a one-shot returns, idle is pending")
    func oneShotPending() {
        director.request(.stretch)
        director.finishClip()
        #expect(state.current == .stretch)
        #expect(state.target == .idle)
        #expect(state.isPending)
    }

    @Test("observers hear of every change of the state")
    func observers() {
        var heard: [String] = []
        let subscription = director.state.observe { heard.append($0.playing.name) }
        director.request(.tea)
        director.finishClip()
        director.request(.idle)
        #expect(heard == ["ano_d_to_r10", "ano_d_to_r10", "ano_r10_to_d"])
        subscription.cancel()
        director.finishClip()
        #expect(heard.count == 3)
    }
}
