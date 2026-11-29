import Testing
@testable import KioskCore

@Suite("RoomSequence")
struct RoomSequenceTests {
    private let wallClips = motion2WallClips

    /// The first hang: walk out, carry the photo in, hang it, then the walk-out again with the frame hung.
    private var firstHang: RoomSequence {
        RoomSequence(
            clips: [graphClip("ano_d_to_r09b"), graphClip("ano_r09b_to_r18c"), graphClip("ano_r18c_to_r19"), graphClip("ano_d_to_r09b")],
            incoming: "p",
            wallClips: wallClips
        )
    }

    @Test("a 10 s clip's frames are all there, and the clip after it starts at its frame 0")
    func longClip() throws {
        let sequence = RoomSequence(clips: [graphClip("ano_r04_post_to_d"), graphClip("ano_idle")])
        #expect(try #require(sequence.at(position: 0, index: 240)).index == 240)
        #expect(try #require(sequence.at(position: 0, index: 300)).index == 240, "past the end is the last frame")
        let after = try #require(sequence.at(position: 1, index: 0))
        #expect(after.clip.name == "ano_idle")
        #expect(sequence.at(position: 2, index: 0) == nil)
        #expect(sequence.at(position: 0, index: -1) == nil)
    }

    @Test("no overlay and no composite before the frame is hung")
    func beforeHung() throws {
        let walk = try #require(firstHang.at(position: 0, index: 0))
        #expect(walk.clip.name == "ano_d_to_r09b")
        #expect(walk.overlayPhoto == nil)
        #expect(walk.compositePhoto == nil)
    }

    @Test("the carried photo is composited while the frame moves in the video")
    func carried() throws {
        let carry = try #require(firstHang.at(position: 1, index: 60))
        #expect(carry.clip.name == "ano_r09b_to_r18c")
        #expect(carry.index == 60)
        #expect(carry.compositePhoto == "p")
        #expect(carry.overlayPhoto == nil)
        #expect(firstHang.at(position: 2, index: 120)?.compositePhoto == "p")
    }

    @Test("the overlay takes over at the first frame of the next clip without the frame")
    func overlayTakesOver() throws {
        let after = try #require(firstHang.at(position: 3, index: 0))
        #expect(after.clip.name == "ano_d_to_r09b")
        #expect(after.position == 3)
        #expect(after.overlayPhoto == "p")
        #expect(after.compositePhoto == nil)
    }

    @Test("a swap composites the old photo out and the new one in")
    func swap() {
        let swap = RoomSequence(
            clips: [graphClip("ano_r19_to_r18c"), graphClip("ano_r18c_to_r09b"), graphClip("ano_r09b_to_r18c"), graphClip("ano_r18c_to_r19"), graphClip("ano_idle")],
            frameAtStart: WallFrame(hung: "old"),
            incoming: "new",
            wallClips: wallClips
        )
        #expect(swap.at(position: 0, index: 0)?.compositePhoto == "old")
        #expect(swap.at(position: 1, index: 1)?.compositePhoto == "old")
        #expect(swap.at(position: 2, index: 1)?.compositePhoto == "new")
        #expect(swap.at(position: 3, index: 1)?.compositePhoto == "new")
        #expect(swap.at(position: 4, index: 0)?.overlayPhoto == "new")
    }

    @Test("looking at the photo composites the hung one")
    func lookAtPhoto() {
        let look = RoomSequence(clips: [graphClip("ano_r19_to_r20"), graphClip("ano_r20_hold")], frameAtStart: WallFrame(hung: "h"), wallClips: wallClips)
        #expect(look.at(position: 0, index: 0)?.compositePhoto == "h")
        #expect(look.at(position: 0, index: 0)?.overlayPhoto == nil)
        #expect(look.at(position: 1, index: 0)?.compositePhoto == "h")
    }

    @Test("night clips are marked night, with the hung frame as overlay")
    func nightClips() throws {
        let night = RoomSequence(clips: [graphClip("ano_dnight_to_r17")], frameAtStart: WallFrame(hung: "h"), wallClips: wallClips)
        let ref = try #require(night.at(position: 0, index: 0))
        #expect(ref.night)
        #expect(ref.overlayPhoto == "h")
        #expect(firstHang.at(position: 0, index: 0)?.night == false)
    }

    @Test("a sequence resting on a hang clip's last frame composites the carried photo")
    func restOnLastFrame() throws {
        let rest = RoomSequence(clips: [graphClip("ano_r18c_to_r19")], frameAtStart: WallFrame(carried: "p"), wallClips: wallClips)
        let ref = try #require(rest.at(position: 0, index: 120))
        #expect(ref.index == 120)
        #expect(ref.compositePhoto == "p")
    }

    @Test("dropping played clips keeps the frame state")
    func dropPlayed() {
        let dropped = firstHang.dropPlayed(3)
        #expect(dropped.clips.count == 1)
        #expect(dropped.frameAtStart == WallFrame(hung: "p"))
        let original = firstHang.at(position: 3, index: 10)
        let kept = dropped.at(position: 0, index: 10)
        #expect(kept?.overlayPhoto == original?.overlayPhoto)
        #expect(kept?.clip == original?.clip)
    }

    @Test("queueing replaces what follows the playing clip")
    func withNext() {
        let queued = RoomSequence(clips: [graphClip("ano_idle"), graphClip("ano_d_to_r10")]).withNext(keep: 1, graphClip("ano_d_to_r04"))
        #expect(queued.clips.map(\.name) == ["ano_idle", "ano_d_to_r04"])
        #expect(queued.withNext(keep: 1, nil).clips.map(\.name) == ["ano_idle"])
    }

    @Test("without the frame clips nothing is ever hung")
    func noFrameClips() {
        let plain = RoomSequence(clips: firstHang.clips, incoming: "p", wallClips: nil)
        #expect(plain.at(position: 3, index: 0)?.overlayPhoto == nil)
    }

    @Test("a withdrawn photo is never drawn, hung or carried")
    func withdrawn() {
        let hungNow = RoomSequence(clips: [graphClip("ano_idle"), graphClip("ano_r19_to_r18c")], frameAtStart: WallFrame(hung: "gone"), wallClips: wallClips)
        #expect(hungNow.at(position: 0, index: 0)?.overlayPhoto == "gone")
        let without = hungNow.withoutPhoto("gone")
        #expect(without.at(position: 0, index: 0)?.overlayPhoto == nil)
        #expect(without.at(position: 1, index: 0)?.compositePhoto == nil)
        #expect(without.dropPlayed(1).withdrawn == without.withdrawn)
    }
}

@Suite("RoomStage")
struct RoomStageTests {
    private let stage = RoomStage(wallClips: motion2WallClips)
    private let idle = graphClip("ano_idle")

    @Test("a restored photo hangs at once and is drawn over the clip she rests on")
    func restored() {
        stage.anchor([idle], frame: stage.wallFrame.value)
        #expect(stage.sequence.at(position: 0, index: 0)?.overlayPhoto == nil)
        stage.restoreHung("a")
        #expect(stage.wallFrame.value == WallFrame(hung: "a"))
        #expect(stage.frameHung, "routes may use the clips with the frame hung")
        #expect(stage.sequence.at(position: 0, index: 0)?.overlayPhoto == "a")
    }

    @Test("a restored photo is drawn over the clips queued after the one playing, and kept when re-anchored")
    func restoredQueued() {
        let tea = graphClip("ano_d_to_r10")
        stage.clipStarted(tea)
        stage.anchor([tea, graphClip("ano_r10_to_d")], frame: stage.frameAtClipStart)
        stage.restoreHung("a")
        #expect(stage.sequence.at(position: 0, index: 0)?.overlayPhoto == "a")
        #expect(stage.sequence.at(position: 1, index: 0)?.overlayPhoto == "a")
        #expect(stage.frameAtClipStart == WallFrame(hung: "a"), "a pump started anew on this clip draws it too")
    }

    @Test("a restored photo comes off the wall like any hung photo")
    func takenDown() {
        stage.anchor([idle], frame: stage.wallFrame.value)
        stage.restoreHung("a")
        stage.takeDownHung()
        #expect(stage.wallFrame.value.hung == nil)
        #expect(!stage.frameHung)
        #expect(stage.sequence.at(position: 0, index: 0)?.overlayPhoto == nil)
        #expect(stage.frameAtClipStart.hung == nil)
    }

    @Test("a restore never replaces a frame on the wall or in her hands")
    func restoreNeverReplaces() {
        let hanging = [graphClip("ano_d_to_r09b"), graphClip("ano_r09b_to_r18c"), graphClip("ano_r18c_to_r19")]
        stage.incoming = "b"
        for clip in hanging {
            stage.clipStarted(clip)
            stage.clipFinished(clip)
        }
        stage.restoreHung("a")
        #expect(stage.wallFrame.value == WallFrame(hung: "b"))

        let carrying = RoomStage(wallClips: motion2WallClips)
        carrying.incoming = "b"
        carrying.clipStarted(hanging[0])
        carrying.clipFinished(hanging[0])
        carrying.clipStarted(hanging[1])
        carrying.restoreHung("a")
        #expect(carrying.wallFrame.value == WallFrame(carried: "b"))
    }

    @Test("a cut drops a carried frame")
    func cut() {
        stage.incoming = "b"
        stage.clipStarted(graphClip("ano_r09b_to_r18c"))
        #expect(stage.wallFrame.value == WallFrame(carried: "b"))
        stage.cut()
        #expect(stage.wallFrame.value == WallFrame())
    }

    @Test("each anchor is numbered")
    func anchors() {
        let before = stage.anchorId
        stage.anchor([idle], frame: WallFrame())
        #expect(stage.anchorId == before + 1)
    }
}

@Suite("RoomVideoFrame")
struct RoomVideoFrameTests {
    @Test("a tall phone fits the width and sits at the bottom")
    func tallPhone() {
        let frame = roomVideoFrame(containerWidth: 1080, containerHeight: 2410)
        #expect(frame.left == 0)
        #expect(frame.width == 1080)
        #expect(abs(frame.height - 1080 * 1236 / 724) < 0.01)
        #expect(abs(frame.top + frame.height - 2410) < 0.01)
    }

    @Test("a screen wider than the clip fits the height and centres")
    func wideScreen() {
        let frame = roomVideoFrame(containerWidth: 800, containerHeight: 1280)
        let width = 1280.0 * 724 / 1236
        #expect(frame.top == 0)
        #expect(frame.height == 1280)
        #expect(abs(frame.width - width) < 0.01)
        #expect(abs(frame.left - (800 - width) / 2) < 0.01)
    }

    @Test("a screen of exactly the clip shape is filled")
    func exactShape() {
        #expect(roomVideoFrame(containerWidth: 724, containerHeight: 1236) == RoomVideoFrame(left: 0, top: 0, width: 724, height: 1236))
    }

    @Test("the seam gradient covers the top 8% of the video")
    func seam() {
        let frame = roomVideoFrame(containerWidth: 1080, containerHeight: 2410)
        #expect(abs(frame.seamHeight - frame.height * 0.08) < 0.01)
    }

    @Test("the wall frame's top comes from the plate rect through the clip mapping")
    func wallFrameTop() {
        #expect(abs(wallFrameClipTop - (294.0 * 1284 / 1672 - 48)) < 0.01)
        #expect(abs(wallFrameClipTop / roomClipHeight - 0.1438) < 0.0001)
    }

    @Test("on the iPhone 12 Pro (390 x 844 pt) the information block ends 8 pt above the frame")
    func iPhoneLayout() {
        let frame = roomVideoFrame(containerWidth: 390, containerHeight: 844)
        let expectedTop = 844 - 390 * 1236 / 724 + 390 * 1236 / 724 * wallFrameClipTop / 1236
        #expect(abs(frame.wallFrameTop - expectedTop) < 0.01)
        #expect(abs(frame.infoMaxBottom - (frame.wallFrameTop - 8)) < 0.01)
    }
}

@Suite("PlaybackWatch")
struct PlaybackWatchTests {
    private func look(_ shouldMove: Bool, failed: Bool = false, clip: String? = "ano_idle", frames: Int = 0) -> PlaybackLook {
        PlaybackLook(shouldMove: shouldMove, failed: failed, place: PlaybackPlace(clip: clip, framesShown: frames))
    }

    @Test("a video that moves is never stuck")
    func moving() {
        var watch = PlaybackWatch()
        for second in 0..<20 {
            watch = watch.next(look(true, frames: second * 24), nowMillis: Int64(second) * 1_000)
            #expect(!watch.stuck)
        }
    }

    @Test("a video standing still mid-clip for 5 s is stuck")
    func stuck() {
        var watch = PlaybackWatch()
        watch = watch.next(look(true, frames: 10), nowMillis: 0)
        watch = watch.next(look(true, frames: 10), nowMillis: 4_999)
        #expect(!watch.stuck)
        watch = watch.next(look(true, frames: 10), nowMillis: 5_000)
        #expect(watch.stuck)
    }

    @Test("a rest or a room off screen is never stuck, and the wait starts over after it")
    func rest() {
        var watch = PlaybackWatch()
        watch = watch.next(look(true, frames: 10), nowMillis: 0)
        watch = watch.next(look(false, frames: 10), nowMillis: 4_000)
        watch = watch.next(look(true, frames: 10), nowMillis: 6_000)
        #expect(!watch.stuck)
        watch = watch.next(look(true, frames: 10), nowMillis: 10_999)
        #expect(!watch.stuck)
        watch = watch.next(look(true, frames: 10), nowMillis: 11_000)
        #expect(watch.stuck)
    }

    @Test("a failed video is stuck after the wait, even at rest")
    func failed() {
        var watch = PlaybackWatch()
        watch = watch.next(look(false, failed: true), nowMillis: 0)
        watch = watch.next(look(false, failed: true), nowMillis: 5_000)
        #expect(watch.stuck)
    }
}
