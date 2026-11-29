import Testing
@testable import KioskCore

@Suite("AnoDirector cuts and plans")
struct AnoDirectorPlanTests {
    /// Stand-in frame clips through the plain away pose (r09), carried like the real ones (plans only).
    private let takeDown = AnoClip(from: .idle, to: .hang, name: "frame_take_down", frameUse: .carry)
    private let carryOut = AnoClip(from: .hang, to: .away, name: "frame_carry_out", frameUse: .carry)
    private let carryIn = AnoClip(from: .away, to: .hang, name: "frame_carry_in", frameUse: .carry)
    private let hang = AnoClip(from: .hang, to: .idle, name: "frame_hang", frameUse: .carry)
    private let director: AnoDirector
    private var state: AnoState { director.value }

    init() {
        director = AnoDirector(graph: ClipGraph(anoClipGraph.clips + [takeDown, carryOut, carryIn, hang]))
    }

    @Test("a cut rests on the first frame of the clip")
    func cutRestsAtStart() {
        director.cut(nightClip)
        #expect(state.resting)
        #expect(state.restingAtStart)
        #expect(state.current == .dNight)
        #expect(state.target == .dNight)
        #expect(state.next == nil)
        #expect(state.cutId == 1)
        #expect(!state.isPending)
    }

    @Test("from a cut, a request plays that same clip")
    func requestFromCut() {
        director.cut(nightClip)
        director.request(.nightEmpty)
        #expect(!state.resting)
        #expect(state.playing.name == "ano_dnight_to_r17")
        #expect(state.next == nil)
        director.finishClip()
        #expect(state.resting)
        #expect(!state.restingAtStart)
        #expect(state.current == .nightEmpty)
    }

    @Test("nothing moves her out of the empty night room but a cut")
    func emptyNightRoom() {
        director.cut(nightClip)
        director.request(.nightEmpty)
        director.finishClip()
        director.request(.tea)
        #expect(state.resting)
        #expect(state.current == .nightEmpty)
        director.restTimerFired()
        #expect(state.resting)
    }

    @Test("a cut drops the queued clip and the plan")
    func cutDropsQueue() {
        director.request(.tea)
        director.cut(morningClip)
        #expect(state.playing.name == "ano_r09_to_d")
        #expect(state.resting)
        #expect(state.plan.isEmpty)
        #expect(state.current == .away)
    }

    @Test("morning walks in and stretches from the cut")
    func morningStretch() {
        director.cut(morningClip)
        director.request(.stretch)
        #expect(director.playUntilRest(includingCurrent: true) == ["ano_r09_to_d", "ano_d_to_r06", "ano_r06_to_d"])
        #expect(state.current == .idle)
    }

    @Test("a rest timer at the start of a cut plays the pose's hold")
    func holdAfterCut() {
        director.cut(morningClip)
        director.restTimerFired()
        #expect(state.playing.name == "ano_r09_hold")
    }

    @Test("a plan plays its clips in order, passing a pose twice")
    func planInOrder() {
        director.requestPlan([takeDown, carryOut, carryIn, hang])
        #expect(director.playUntilRest(includingCurrent: true) == ["frame_take_down", "frame_carry_out", "frame_carry_in", "frame_hang"])
        #expect(state.current == .idle)
        #expect(state.plan.isEmpty)
        #expect(!state.isPending)
    }

    @Test("a plan starting elsewhere is reached by the shortest route")
    func planRoute() {
        director.requestPlan([carryIn, hang])
        #expect(director.playUntilRest(includingCurrent: true) == ["ano_d_to_r09", "frame_carry_in", "frame_hang"])
    }

    @Test("a plan requested while a clip plays waits for the clip boundary")
    func planWaits() {
        director.request(.tea)
        director.requestPlan([takeDown, carryOut])
        #expect(state.playing.name == "ano_d_to_r10")
        #expect(state.next?.name == "ano_r10_to_d")
        #expect(director.playUntilRest(includingCurrent: true) == ["ano_d_to_r10", "ano_r10_to_d", "frame_take_down", "frame_carry_out"])
        #expect(state.current == .away)
    }

    @Test("a request before a plan starts replaces it")
    func requestReplacesPlan() {
        director.request(.tea)
        director.requestPlan([takeDown, carryOut])
        director.request(.stretch)
        #expect(state.plan.isEmpty)
        #expect(state.target == .stretch)
    }

    @Test("while she carries the frame, a request waits and plays once the plan is done")
    func deferredDuringPlan() {
        director.requestPlan([takeDown, carryOut, carryIn, hang])
        director.request(.tea)
        #expect(state.target == .idle)
        #expect(state.deferred == [.tea])
        #expect(director.playUntilRest(includingCurrent: true) == ["frame_take_down", "frame_carry_out", "frame_carry_in", "frame_hang", "ano_d_to_r10"])
        #expect(state.current == .tea)
    }

    @Test("a plan is pending until its last clip is done")
    func planPending() {
        director.requestPlan([takeDown, hang])
        #expect(state.isPending)
        director.finishClip()
        #expect(state.isPending)
    }
}

@Suite("AnoDirector and the wall frame")
struct AnoDirectorFrameTests {
    private final class Hung {
        var value = false
    }

    private let hung = Hung()
    private let director: AnoDirector
    private var state: AnoState { director.value }
    private let wallClips = motion2WallClips

    init() {
        let hung = self.hung
        director = AnoDirector(graph: anoClipGraph) { hung.value }
    }

    @Test("looking at the photo needs a photo on the wall")
    func lookNeedsPhoto() {
        director.request(.lookAtPhoto)
        #expect(state.resting, "ignored: nothing hangs")
        #expect(state.target == .idle)
        hung.value = true
        director.request(.lookAtPhoto)
        #expect(state.playing.name == "ano_r19_to_r20")
        #expect(state.target == .lookAtPhoto)
    }

    @Test("the menu offers only reachable poses")
    func menu() {
        #expect(!director.reachablePoses().contains(.lookAtPhoto))
        #expect(director.reachablePoses().contains(.tea))
        hung.value = true
        #expect(director.reachablePoses().contains(.lookAtPhoto))
    }

    @Test("a pose whose clips are not bundled is not offered")
    func notBundled() {
        let withoutAway = AnoDirector(graph: anoClipGraph.onlyAvailable { !$0.contains("r09_") && $0 != "ano_d_to_r09" })
        #expect(!withoutAway.reachablePoses().contains(.away))
        withoutAway.request(.away)
        #expect(withoutAway.value.resting)
        #expect(withoutAway.value.target == .idle)
    }

    @Test("writing asked while she carries the frame plays after the hang, then the letter")
    func writingAfterHang() throws {
        director.requestPlan([wallClips.toAway, wallClips.carryIn, wallClips.hang])
        let (writing, write) = AutoWriting().onCaptioningStarted(state)
        director.request(try #require(write))
        #expect(state.deferred == [.writeLetter])
        #expect(state.target == .idle)
        let (_, done) = writing.onNoteFinished(state, sent: true)
        director.request(try #require(done))
        #expect(state.deferred == [.writeLetter, .letterDone])
        #expect(director.playUntilRest(includingCurrent: true) == [
            "ano_d_to_r09b", "ano_r09b_to_r18c", "ano_r18c_to_r19", "ano_d_to_r04", "ano_r04_post_to_d",
        ])
        #expect(state.current == .idle)
        #expect(state.deferred.isEmpty)
    }

    @Test("a pose she could not reach even from the desk is not deferred")
    func unreachableNotDeferred() {
        director.requestPlan([wallClips.toAway, wallClips.carryIn, wallClips.hang])
        director.request(.lookAtPhoto)
        #expect(state.deferred.isEmpty)
    }

    @Test("a cut drops what was deferred")
    func cutDropsDeferred() {
        director.requestPlan([wallClips.toAway, wallClips.carryIn, wallClips.hang])
        director.request(.tea)
        director.cut(nightClip)
        #expect(state.deferred.isEmpty)
    }

    @Test("at most four requests wait while she carries the frame")
    func deferredLimit() {
        director.requestPlan([wallClips.toAway, wallClips.carryIn, wallClips.hang])
        for pose in [AnoPose.tea, .nap, .tea, .nap, .tea, .nap] { director.request(pose) }
        #expect(state.deferred == [.tea, .nap, .tea, .nap])
        director.request(.nap)
        #expect(state.deferred.count == 4)
    }
}

@Suite("AutoWriting")
struct AutoWritingTests {
    private func stateAt(_ target: AnoPose, deferred: [AnoPose] = []) -> AnoState {
        AnoState(playing: anoClipGraph.hold(of: .idle)!, next: nil, target: target, resting: true, deferred: deferred)
    }

    @Test("from idle she starts writing when a note is written")
    func startsWriting() {
        let (state, request) = AutoWriting().onCaptioningStarted(stateAt(.idle))
        #expect(request == .writeLetter)
        #expect(state.active)
    }

    @Test("a sent note ends with posting the letter; one not sent with a plain return to idle")
    func endings() {
        let (state, request) = AutoWriting(active: true).onNoteFinished(stateAt(.writeLetter), sent: true)
        #expect(request == .letterDone)
        #expect(!state.active)
        #expect(AutoWriting(active: true).onNoteFinished(stateAt(.writeLetter), sent: false).1 == .idle)
    }

    @Test("a pose picked from the menu is left alone at the start and at the end")
    func menuPoseLeftAlone() {
        let (started, startRequest) = AutoWriting().onCaptioningStarted(stateAt(.tea))
        #expect(startRequest == nil)
        #expect(!started.active)
        let (ended, endRequest) = AutoWriting(active: true).onNoteFinished(stateAt(.tea), sent: true)
        #expect(endRequest == nil)
        #expect(!ended.active)
    }

    @Test("writing picked from the menu is not ended by a note")
    func menuWriting() {
        let (started, request) = AutoWriting().onCaptioningStarted(stateAt(.writeLetter))
        #expect(request == nil)
        #expect(!started.active)
        #expect(started.onNoteFinished(stateAt(.writeLetter), sent: true).1 == nil)
    }

    @Test("with the real director a sent note plays writing, then she posts the letter")
    func realDirector() {
        let director = AnoDirector()
        let (writing, start) = AutoWriting().onCaptioningStarted(director.value)
        start.map(director.request)
        #expect(director.value.target == .writeLetter)
        #expect(director.value.playing.name == "ano_d_to_r04")
        let (_, end) = writing.onNoteFinished(director.value, sent: true)
        end.map(director.request)
        #expect(director.value.target == .idle)
        #expect(director.value.next?.name == "ano_r04_post_to_d")
    }

    @Test("a note finished while the writing waits behind the wall frame ends with posting; a second note keeps the writing")
    func deferredWriting() {
        let (ended, request) = AutoWriting(active: true).onNoteFinished(stateAt(.idle, deferred: [.writeLetter]), sent: true)
        #expect(request == .letterDone)
        #expect(!ended.active)
        let (kept, again) = AutoWriting(active: true).onCaptioningStarted(stateAt(.idle, deferred: [.writeLetter]))
        #expect(again == nil)
        #expect(kept.active)
    }
}
