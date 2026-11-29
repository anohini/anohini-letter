import Testing
@testable import KioskCore

/// The visit is due this long after the first letter in these tests.
private let delay: Int64 = 300_000

/// Far longer than anything here waits for.
private let longEnough: Int64 = 3_600_000

@Suite("NihiMailbox")
struct NihiMailboxTests {
    @Test("the first letter sets the due time; later ones go in the same visit")
    func dueTime() throws {
        let box = NihiMailbox().posted(nowMillis: 1_000, delayMillis: delay)
        #expect(box.letters == 1)
        #expect(box.dueAtMillis == 1_000 + delay)
        let two = box.posted(nowMillis: 60_000, delayMillis: delay)
        #expect(two.letters == 2)
        #expect(two.dueAtMillis == 1_000 + delay)
        #expect(!two.isDue(nowMillis: delay))
        #expect(two.isDue(nowMillis: 1_000 + delay))
        #expect(two.collected() == NihiMailbox())
        #expect(two.collected().isEmpty)
    }

    @Test("an empty box is never due; come-now moves the due time earlier only")
    func comeNow() {
        #expect(!NihiMailbox().isDue(nowMillis: longEnough))
        #expect(NihiMailbox().dueBy(5) == NihiMailbox())
        let box = NihiMailbox().posted(nowMillis: 0, delayMillis: delay)
        #expect(box.dueBy(10).dueAtMillis == 10)
        #expect(box.dueBy(delay + 10).dueAtMillis == delay)
    }

    @Test("letters need a due time, and only letters have one")
    func invariants() {
        #expect(NihiMailbox(letters: 1, dueAtMillis: nil) == nil)
        #expect(NihiMailbox(letters: 0, dueAtMillis: 5) == nil)
        #expect(NihiMailbox(letters: -1, dueAtMillis: 5) == nil)
        #expect(NihiMailbox(letters: 2, dueAtMillis: 5)?.letters == 2)
    }

    @Test("visit delays are 5 to 10 minutes")
    func delays() {
        var random = SystemRandomNumberGenerator()
        for _ in 0..<100 {
            #expect((nihiDelayMinMillis...nihiDelayMaxMillis).contains(nihiVisitDelayMillis(using: &random)))
        }
    }

    @Test("a visit starts only when a frame change could, and nothing waits")
    func mayStart() {
        let resting = AnoDirector().value
        #expect(mayStartNihiVisit(resting, night: false, writing: false))
        #expect(!mayStartNihiVisit(resting, night: true, writing: false))
        #expect(!mayStartNihiVisit(resting, night: false, writing: true))
        var waiting = resting
        waiting.deferred = [.tea]
        #expect(!mayStartNihiVisit(waiting, night: false, writing: false))
    }
}

@Suite("NihiVisitClips")
struct NihiVisitClipsTests {
    private let visit = motion2Visit

    @Test("the motion-2 visit clips, in order, from the desk back to it")
    func clips() {
        #expect(visit.inOrder.map(\.name) == ["ano_d_to_r21", "ano_r21_to_r22", "ano_r22_to_r23", "ano_r23_to_d"])
        #expect(visit.inOrder.allSatisfy { $0.planOnly })
        #expect(visit.walkIn.from == .idle && visit.wave.to == .idle)
        #expect(NihiVisitClips.motion2(anoClipGraph.onlyAvailable { $0 != "ano_r22_to_r23" }) == nil)
        #expect(NihiVisitClips(walkIn: visit.walkIn, collect: visit.leave, leave: visit.collect, wave: visit.wave) == nil)
    }

    @Test("the visit plays as one plan and is in progress until she rests after the wave")
    func inProgress() {
        let director = AnoDirector()
        #expect(!visit.inProgress(director.value))
        director.requestPlan(visit.inOrder)
        #expect(visit.inProgress(director.value))
        #expect(director.playUntilRest(includingCurrent: true) == visit.inOrder.map(\.name))
        #expect(!visit.inProgress(director.value), "back at her desk")
    }

    @Test("a request during the visit waits until she is back at the desk")
    func requestWaits() {
        let director = AnoDirector()
        director.requestPlan(visit.inOrder)
        director.request(.tea)
        #expect(director.value.deferred == [.tea])
        #expect(director.playUntilRest(includingCurrent: true) == visit.inOrder.map(\.name) + ["ano_d_to_r10"])
    }

    @Test("a cut ends the visit")
    func cutEnds() {
        let director = AnoDirector()
        director.requestPlan(visit.inOrder)
        director.cut(nightClip)
        #expect(!visit.inProgress(director.value))
    }
}

/// Nihi's visits with a director and a fake clock.
private final class NihiRig {
    let scheduler = FakeRoomScheduler()
    let director = AnoDirector()
    let visit = motion2Visit
    var night = false
    var writing = false
    private(set) var runner: NihiVisitRunner!

    var state: AnoState { director.value }
    var visiting: Bool { visit.inProgress(state) }

    init(nightPhase: (() -> Bool)? = nil) {
        runner = NihiVisitRunner(
            director: director,
            clips: visit,
            allowed: { [unowned self] in mayStartNihiVisit($0, night: nightPhase?() ?? self.night, writing: self.writing) },
            scheduler: scheduler,
            nextDelay: { delay }
        )
        runner.run()
    }

    /// She writes a note and posts the letter into the mailbox, then rests at her desk.
    func postLetter() {
        writing = true
        director.request(.writeLetter)
        director.playUntilRest()
        writing = false
        director.request(.letterDone)
        director.playUntilRest()
    }
}

@Suite("NihiVisitRunner")
struct NihiVisitRunnerTests {
    @Test("no letter, no visit")
    func noLetter() {
        let rig = NihiRig()
        rig.scheduler.advance(by: longEnough)
        #expect(!rig.visiting)
    }

    @Test("a posted letter is counted and Nihi comes when it is due")
    func comesWhenDue() {
        let rig = NihiRig()
        rig.postLetter()
        #expect(rig.state.playing.name == postLetterClipName)
        #expect(rig.runner.mailbox.value.letters == 1)
        rig.scheduler.advance(by: delay - 1_000)
        #expect(!rig.visiting, "not before the due time")
        rig.scheduler.advance(by: 2_000)
        #expect(rig.state.playing == rig.visit.walkIn)
        #expect(rig.state.plan == Array(rig.visit.inOrder.dropFirst()))
    }

    @Test("resting after the posting is not another letter")
    func restIsNotALetter() {
        let rig = NihiRig()
        rig.postLetter()
        rig.director.restTimerFired()
        rig.director.finishClip()
        #expect(rig.runner.mailbox.value.letters == 1)
    }

    @Test("the mailbox empties when Nihi takes the letter out, and he comes once")
    func comesOnce() {
        let rig = NihiRig()
        rig.postLetter()
        rig.scheduler.advance(by: delay + 1)
        #expect(rig.state.playing == rig.visit.walkIn)
        #expect(rig.runner.mailbox.value.letters == 1)
        rig.director.finishClip()
        #expect(rig.state.playing == rig.visit.collect)
        #expect(rig.runner.mailbox.value.isEmpty)
        rig.director.playUntilRest()
        #expect(rig.state.playing == rig.visit.wave)
        rig.scheduler.advance(by: longEnough)
        #expect(rig.state.resting, "no second visit")
        #expect(rig.state.playing == rig.visit.wave)
    }

    @Test("two letters posted before he comes go in one visit")
    func twoLetters() {
        let rig = NihiRig()
        rig.postLetter()
        rig.scheduler.advance(by: 60_000)
        rig.postLetter()
        #expect(rig.runner.mailbox.value.letters == 2)
        rig.scheduler.advance(by: delay - 60_000 - 1_000)
        #expect(!rig.visiting, "the due time is the first letter's")
        rig.scheduler.advance(by: 2_000)
        #expect(rig.state.playing == rig.visit.walkIn)
        rig.director.playUntilRest()
        #expect(rig.runner.mailbox.value.isEmpty)
        rig.scheduler.advance(by: longEnough)
        #expect(rig.state.playing == rig.visit.wave)
    }

    @Test("not at night; he comes once it is day and she rests at her desk")
    func notAtNight() {
        let rig = NihiRig()
        rig.postLetter()
        rig.night = true
        rig.scheduler.advance(by: delay + longEnough)
        #expect(!rig.visiting)
        rig.night = false
        rig.director.restTimerFired()
        #expect(!rig.visiting, "not while she moves")
        rig.director.finishClip()
        #expect(rig.state.playing == rig.visit.walkIn)
    }

    @Test("not while a note is written; he comes once she has put the pen down")
    func notWhileWriting() {
        let rig = NihiRig()
        rig.postLetter()
        rig.scheduler.advance(by: delay - 1_000)
        rig.writing = true
        rig.director.request(.writeLetter)
        rig.scheduler.advance(by: 2_000)
        rig.director.playUntilRest()
        #expect(rig.state.current == .writeLetter)
        rig.scheduler.advance(by: longEnough)
        #expect(!rig.visiting)
        rig.writing = false
        rig.director.request(.idle)
        #expect(rig.state.playing.name == "ano_r04_to_d")
        #expect(!rig.visiting)
        rig.director.finishClip()
        #expect(rig.state.playing == rig.visit.walkIn)
    }

    @Test("a cut before he takes the letter leaves it in the box, and he comes again later")
    func cutBeforeCollect() {
        let rig = NihiRig()
        rig.postLetter()
        rig.scheduler.advance(by: delay + 1)
        #expect(rig.state.playing == rig.visit.walkIn)
        rig.director.cut(nightClip)
        #expect(rig.runner.mailbox.value.letters == 1)
        rig.night = true
        rig.scheduler.advance(by: longEnough)
        #expect(!rig.visiting)
        rig.night = false
        rig.director.cut(morningClip)
        rig.director.request(.idle)
        #expect(!rig.visiting)
        rig.director.finishClip()
        #expect(rig.state.playing == rig.visit.walkIn)
        rig.director.finishClip()
        #expect(rig.runner.mailbox.value.isEmpty)
    }

    @Test("come now brings him at once for a waiting letter, once she is free")
    func comeNow() {
        let rig = NihiRig()
        rig.postLetter()
        rig.scheduler.advance(by: 1_000)
        rig.director.request(.tea)
        #expect(rig.runner.comeNow())
        #expect(!rig.visiting)
        rig.director.request(.idle)
        rig.director.finishClip()
        #expect(rig.state.playing.name == "ano_r10_to_d")
        #expect(!rig.visiting)
        rig.director.finishClip()
        #expect(rig.state.playing == rig.visit.walkIn)
    }

    @Test("come now without a letter does nothing")
    func comeNowEmpty() {
        let rig = NihiRig()
        #expect(!rig.runner.comeNow())
        rig.scheduler.advance(by: longEnough)
        #expect(!rig.visiting)
        #expect(rig.runner.mailbox.value.isEmpty)
    }
}

@Suite("Nihi and the night")
struct NihiNightTests {
    private final class NightRig {
        let rig: NihiRig
        let roomNight: RoomNight
        let keep: RoomCancellable

        init() {
            var night: RoomNight?
            rig = NihiRig(nightPhase: { night?.phase.value == .night })
            let (shown, keep) = everyCutShown(rig.director)
            let visit = rig.visit
            roomNight = RoomNight(director: rig.director, scheduler: rig.scheduler, shownCut: shown.id, busy: visit.inProgress)
            night = roomNight
            self.keep = keep
        }

        /// The morning: the room cuts to the empty room, she walks in, stretches and comes to her desk.
        func morning() {
            roomNight.morning()
            rig.scheduler.advance(by: morningEmptyMillis + 1)
            var count = 0
            while !(rig.visiting || rig.state.resting) && count < 20 {
                rig.director.finishClip()
                count += 1
            }
        }
    }

    @Test("the night waits for the visit, at most a minute, and the letters he took are gone")
    func nightWaitsForVisit() {
        let night = NightRig()
        let rig = night.rig
        rig.director.request(.letterDone)
        rig.director.playUntilRest()
        rig.scheduler.advance(by: delay + 1)
        #expect(rig.state.playing == rig.visit.walkIn)
        rig.director.finishClip()
        #expect(rig.runner.mailbox.value.isEmpty)
        night.roomNight.night()
        #expect(night.roomNight.phase.value == .night)
        #expect(rig.state.playing == rig.visit.collect, "the night does not cut into the visit")
        rig.director.playUntilRest()
        #expect(rig.state.playing == nightClip, "the night comes after her wave")
        night.morning()
        #expect(rig.state.resting, "back at her desk")
        rig.scheduler.advance(by: longEnough)
        #expect(!rig.visiting, "no second visit for the same letter")
        night.keep.cancel()
    }

    @Test("a visit the night cut before he took the letters leaves them, and he comes again by day")
    func nightCutsVisit() {
        let night = NightRig()
        let rig = night.rig
        rig.director.request(.letterDone)
        rig.director.playUntilRest()
        rig.scheduler.advance(by: delay + 1)
        #expect(rig.state.playing == rig.visit.walkIn)
        night.roomNight.night()
        // The walk-in never ends (the player is stuck): the night goes ahead after a minute.
        rig.scheduler.advance(by: nightBusyWaitMillis + 1)
        #expect(rig.state.playing == nightClip)
        #expect(rig.runner.mailbox.value.letters == 1, "the letter is still in the box")
        rig.scheduler.advance(by: longEnough)
        #expect(!rig.visiting, "he does not come at night")
        night.morning()
        #expect(rig.state.playing == rig.visit.walkIn, "he comes again once she rests at her desk")
        rig.director.finishClip()
        #expect(rig.state.playing == rig.visit.collect)
        #expect(rig.runner.mailbox.value.isEmpty)
        night.keep.cancel()
    }
}
