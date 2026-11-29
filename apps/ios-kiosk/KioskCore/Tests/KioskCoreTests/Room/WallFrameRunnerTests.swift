import Testing
@testable import KioskCore

/// Far longer than anything here waits for.
private let longEnough: Int64 = 3_600_000

/// A wall-frame runner with everything it works with, as the room wires it.
private final class WallFrameRig {
    let scheduler = FakeRoomScheduler()
    let stage = RoomStage(wallClips: motion2WallClips)
    let director: AnoDirector
    let fade: RoomFade
    let photoIds: RoomSignal<[String]?>
    let store: FakeHungPhotoStore?
    var prepared: [String] = []
    var night = false
    var prepareResult: (String) -> Bool = { _ in true }
    var allowedOverride: ((AnoState) -> Bool)?
    private var runner: WallFrameRunner?

    init(photoIds: [String]?, store: FakeHungPhotoStore? = nil) {
        let stage = self.stage
        director = AnoDirector(graph: anoClipGraph) { stage.frameHung }
        fade = RoomFade(scheduler: scheduler)
        self.photoIds = RoomSignal(photoIds)
        self.store = store
    }

    var clips: WallFrameClips { motion2WallClips }
    var state: AnoState { director.value }

    @discardableResult
    func run() -> WallFrameRunner {
        let runner = WallFrameRunner(
            director: director,
            stage: stage,
            photoIds: photoIds,
            prepare: { [unowned self] id, done in
                self.prepared.append(id)
                done(self.prepareResult(id))
            },
            allowed: { [unowned self] state in self.allowedOverride?(state) ?? mayStartFramePlan(state, night: self.night, writing: false) },
            fade: fade,
            store: store,
            scheduler: scheduler,
            nextInterval: { 300_000 }
        )
        self.runner = runner
        runner.run()
        return runner
    }

    /// Hangs `photo` as if the hang plan had played (the stage advanced by the pump).
    func hungOnTheWall(_ photo: String) {
        stage.incoming = photo
        played(clips.toAway, clips.carryIn, clips.hang)
    }

    /// Plays `clips` on the stage as the pump would (the director is not advanced).
    func played(_ clips: AnoClip...) {
        for clip in clips {
            stage.clipStarted(clip)
            stage.clipFinished(clip)
        }
    }

    /// Plays the director's clips on the stage, as the pump does, until she rests.
    func playOnStageUntilRest() {
        var count = 0
        while !state.resting && count < 50 {
            let started = state.playing
            stage.clipStarted(started)
            stage.clipFinished(started)
            director.finishClip()
            count += 1
        }
    }
}

@Suite("WallFrameRunner")
struct WallFrameRunnerTests {
    @Test("a photo that cannot be decoded is skipped and the next one is hung")
    func undecodable() {
        let rig = WallFrameRig(photoIds: ["broken", "good"])
        rig.prepareResult = { $0 != "broken" }
        rig.run()
        #expect(rig.prepared == ["broken"])
        #expect(rig.state.plan.isEmpty)
        rig.scheduler.advance(by: framePlanRetryMillis + 1)
        #expect(rig.prepared == ["broken", "good"])
        #expect(rig.stage.incoming == "good")
        #expect(rig.state.plan.first == rig.clips.carryIn)
    }

    @Test("a deleted photo comes off the wall behind a fade while she rests at the desk")
    func deletedTakenDown() {
        let rig = WallFrameRig(photoIds: ["a"])
        rig.hungOnTheWall("a")
        rig.run()
        #expect(rig.stage.wallFrame.value.hung == "a")
        rig.photoIds.set([])
        #expect(rig.fade.dark.value, "the room fades to dark first")
        #expect(rig.stage.wallFrame.value.hung == "a")
        rig.scheduler.advance(by: roomFadeMillis + 1)
        #expect(rig.stage.wallFrame.value.hung == nil)
        #expect(rig.stage.sequence.withdrawn.contains("a"), "the renderer stops drawing it")
        rig.scheduler.advance(by: roomFadeSettleMillis)
        #expect(!rig.fade.dark.value)
    }

    @Test("a deleted photo waits while the frame is in the video")
    func deletedWaitsForVideo() {
        let rig = WallFrameRig(photoIds: ["a"])
        rig.run()
        rig.playOnStageUntilRest()
        #expect(rig.state.playing == rig.clips.hang)
        #expect(rig.stage.wallFrame.value.hung == "a")
        rig.photoIds.set([])
        #expect(!rig.fade.dark.value, "not on the hang clip's last frame")
        rig.director.restTimerFired()
        rig.director.clipEnded()
        #expect(rig.fade.dark.value)
        rig.scheduler.advance(by: roomFadeMillis + 1)
        #expect(rig.stage.wallFrame.value.hung == nil)
    }

    @Test("a deleted photo with others left is replaced by a first hang, not swapped in view")
    func deletedReplaced() {
        let rig = WallFrameRig(photoIds: ["b"])
        rig.hungOnTheWall("a")
        rig.run()
        #expect(rig.state.plan.isEmpty)
        rig.scheduler.advance(by: roomFadeMillis + roomFadeSettleMillis + framePlanRetryMillis + 1)
        #expect(rig.stage.wallFrame.value.hung == nil)
        #expect(rig.stage.incoming == "b")
        #expect(rig.state.playing == rig.clips.toAway)
        #expect(rig.state.target == .idle)
    }

    @Test("a frame change the night cuts mid-way leaves the runner free, and the wall is hung again by day")
    func nightCutsChange() {
        let rig = WallFrameRig(photoIds: ["b", "a"])
        rig.hungOnTheWall("a")
        rig.run()
        #expect(rig.state.playing == rig.clips.takeDown)
        rig.stage.clipStarted(rig.clips.takeDown)
        #expect(rig.stage.wallFrame.value == WallFrame(carried: "a"))
        rig.night = true
        rig.director.cut(nightClip)
        rig.stage.cut()
        #expect(rig.stage.wallFrame.value == WallFrame())
        #expect(rig.state.plan.isEmpty)
        rig.scheduler.advance(by: longEnough)
        #expect(rig.state.playing == nightClip, "nothing new at night")
        rig.night = false
        rig.director.cut(morningClip)
        rig.stage.cut()
        rig.director.request(.idle)
        rig.director.clipEnded()
        #expect(rig.state.playing == rig.clips.toAway)
        #expect(rig.state.plan == [rig.clips.carryIn, rig.clips.hang])
        #expect(rig.stage.incoming == "b")
    }

    @Test("change now starts the next change at once when she is free, and only then")
    func changeNow() {
        let rig = WallFrameRig(photoIds: ["a", "b"])
        rig.hungOnTheWall("a")
        rig.allowedOverride = { _ in false }
        let runner = rig.run()
        var started: Bool?
        runner.changeNow { started = $0 }
        #expect(started == false)
        rig.allowedOverride = nil
        runner.changeNow { started = $0 }
        #expect(started == true)
        #expect(rig.state.playing == rig.clips.takeDown)
        #expect(rig.stage.incoming == "b")
    }
}

@Suite("WallFrameRunner restore")
struct WallFrameRestoreTests {
    /// The fade through dark of a restore, from its start to the room being light again.
    private let restoreFade = roomFadeMillis + roomFadeSettleMillis

    @Test("the restored photo is the saved one, if the family still has it")
    func restoredChoice() {
        #expect(restoredHung("a", photoIds: ["b", "a"]) == "a")
        #expect(restoredHung("a", photoIds: ["b"]) == nil, "deleted by the family")
        #expect(restoredHung("a", photoIds: []) == nil, "no photos left")
        #expect(restoredHung(nil, photoIds: ["a"]) == nil, "nothing was saved")
        #expect(isWithdrawn("a", photoIds: ["b"]))
        #expect(!isWithdrawn(nil, photoIds: []))
    }

    @Test("a saved photo the family still has fades in on the wall at start, with no clips")
    func restores() {
        let rig = WallFrameRig(photoIds: ["a", "b"], store: FakeHungPhotoStore(saved: "a"))
        rig.stage.anchor([rig.state.playing], frame: rig.stage.wallFrame.value)
        rig.run()
        #expect(rig.prepared == ["a"])
        #expect(rig.fade.dark.value, "the room fades to dark first")
        #expect(rig.stage.wallFrame.value.hung == nil)
        rig.scheduler.advance(by: roomFadeMillis + 1)
        #expect(rig.stage.wallFrame.value == WallFrame(hung: "a"))
        #expect(rig.stage.sequence.at(position: 0, index: 0)?.overlayPhoto == "a", "drawn over the clip she rests on")
        #expect(rig.state.resting && rig.state.plan.isEmpty, "no clips: she never left the desk")
        #expect(rig.state.target == .idle)
        rig.scheduler.advance(by: roomFadeSettleMillis)
        #expect(!rig.fade.dark.value)
    }

    @Test("after a restore the next swap comes a swap interval later")
    func swapAfterRestore() {
        let rig = WallFrameRig(photoIds: ["a", "b"], store: FakeHungPhotoStore(saved: "a"))
        rig.run()
        rig.scheduler.advance(by: restoreFade + 299_000)
        #expect(rig.state.plan.isEmpty, "no swap yet")
        #expect(rig.stage.wallFrame.value.hung == "a")
        rig.scheduler.advance(by: 2_000)
        #expect(rig.state.playing == rig.clips.takeDown)
        #expect(rig.stage.incoming == "b")
    }

    @Test("a restored photo that is the family's only one stays")
    func onlyPhotoStays() {
        let rig = WallFrameRig(photoIds: ["a"], store: FakeHungPhotoStore(saved: "a"))
        rig.run()
        rig.scheduler.advance(by: restoreFade + 30 * 60_000)
        #expect(rig.stage.wallFrame.value.hung == "a")
        #expect(rig.state.plan.isEmpty)
        #expect(!rig.fade.dark.value)
    }

    @Test("the restore waits for the photo list, and the list not loaded yet never takes the photo down")
    func waitsForList() {
        let store = FakeHungPhotoStore(saved: "a")
        let rig = WallFrameRig(photoIds: nil, store: store)
        rig.run()
        rig.scheduler.advance(by: 60_000)
        #expect(rig.prepared.isEmpty, "nothing decided before the list has loaded")
        #expect(rig.stage.wallFrame.value.hung == nil)
        #expect(rig.state.plan.isEmpty)
        #expect(!rig.fade.dark.value)
        #expect(store.saved == "a", "the empty wall at start does not forget the saved photo")
        rig.photoIds.set(["a"])
        #expect(rig.fade.dark.value)
        rig.scheduler.advance(by: restoreFade + 1)
        #expect(rig.stage.wallFrame.value.hung == "a")
        rig.scheduler.advance(by: 10 * 60_000)
        #expect(rig.stage.wallFrame.value.hung == "a")
        #expect(!rig.fade.dark.value)
    }

    @Test("a saved photo the family deleted is not restored: the first photo is hung at once")
    func deletedNotRestored() {
        let rig = WallFrameRig(photoIds: ["b"], store: FakeHungPhotoStore(saved: "gone"))
        rig.run()
        #expect(rig.prepared == ["b"])
        #expect(!rig.fade.dark.value)
        #expect(rig.state.playing == rig.clips.toAway)
        #expect(rig.state.plan == [rig.clips.carryIn, rig.clips.hang])
        #expect(rig.stage.incoming == "b")
    }

    @Test("a sample picture saved by an earlier debug run is not among the family's photos: the first one is hung once they load")
    func samplePictureNotRestored() {
        let store = FakeHungPhotoStore(saved: "placeholder-sunset")
        let rig = WallFrameRig(photoIds: nil, store: store)
        rig.run()
        #expect(rig.prepared.isEmpty, "nothing decided before the family's photos have loaded")
        rig.photoIds.set(["f1", "f2"])
        #expect(rig.prepared == ["f1"], "the sample picture is never prepared")
        #expect(!rig.fade.dark.value)
        #expect(rig.state.playing == rig.clips.toAway)
        #expect(rig.stage.incoming == "f1")
        rig.playOnStageUntilRest()
        #expect(rig.stage.wallFrame.value.hung == "f1")
        #expect(store.saved == "f1", "the family's photo replaces the sample picture in the store")
    }

    @Test("a saved photo that cannot be decoded is not restored: the first photo is hung at once")
    func undecodableNotRestored() {
        let rig = WallFrameRig(photoIds: ["b", "a"], store: FakeHungPhotoStore(saved: "a"))
        rig.prepareResult = { $0 != "a" }
        rig.run()
        #expect(rig.prepared == ["a", "b"])
        #expect(!rig.fade.dark.value)
        #expect(rig.stage.wallFrame.value.hung == nil)
        #expect(rig.state.playing == rig.clips.toAway)
        #expect(rig.stage.incoming == "b")
    }

    @Test("without a saved photo the first photo is hung at once, as before")
    func noSaved() {
        let rig = WallFrameRig(photoIds: ["a"], store: FakeHungPhotoStore())
        rig.run()
        #expect(!rig.fade.dark.value)
        #expect(rig.state.playing == rig.clips.toAway)
        #expect(rig.stage.incoming == "a")
    }

    @Test("a restore ignores the frame-change rule: at night a hung frame simply stays")
    func restoreAtNight() {
        let rig = WallFrameRig(photoIds: ["a", "b"], store: FakeHungPhotoStore(saved: "a"))
        rig.allowedOverride = { _ in false }
        rig.run()
        rig.scheduler.advance(by: restoreFade + 1)
        #expect(rig.stage.wallFrame.value.hung == "a")
        rig.scheduler.advance(by: 30 * 60_000)
        #expect(rig.state.plan.isEmpty, "no frame changes while they are not allowed")
    }

    @Test("the hung photo is saved, and cleared once she starts taking it down")
    func saves() {
        let store = FakeHungPhotoStore()
        let rig = WallFrameRig(photoIds: ["a", "b"], store: store)
        rig.run()
        #expect(store.writes.isEmpty, "the empty wall at start is not saved")
        rig.played(rig.clips.toAway, rig.clips.carryIn, rig.clips.hang)
        #expect(store.saved == "a")
        rig.stage.incoming = "b"
        rig.stage.clipStarted(rig.clips.takeDown)
        #expect(store.saved == nil, "a restart in the middle of a swap is a first hang")
        #expect(store.writes == ["a", nil])
    }

    @Test("a restored photo the family deletes later comes off the wall and is forgotten")
    func restoredThenDeleted() {
        let store = FakeHungPhotoStore(saved: "a")
        let rig = WallFrameRig(photoIds: ["a"], store: store)
        rig.run()
        rig.scheduler.advance(by: restoreFade + 1)
        #expect(rig.stage.wallFrame.value.hung == "a")
        rig.photoIds.set([])
        #expect(rig.fade.dark.value)
        rig.scheduler.advance(by: roomFadeMillis + 1)
        #expect(rig.stage.wallFrame.value.hung == nil)
        #expect(store.saved == nil)
    }
}
