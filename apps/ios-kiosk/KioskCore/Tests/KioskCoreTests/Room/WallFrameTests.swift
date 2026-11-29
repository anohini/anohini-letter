import Foundation
import Testing
@testable import KioskCore

@Suite("WallFrame")
struct WallFrameTests {
    private let clips = motion2WallClips

    @Test("the motion-2 frame clips are found by name")
    func clipNames() {
        #expect(clips.takeDown.name == "ano_r19_to_r18c")
        #expect(clips.carryOut.name == "ano_r18c_to_r09b")
        #expect(clips.carryIn.name == "ano_r09b_to_r18c")
        #expect(clips.hang.name == "ano_r18c_to_r19")
        #expect(clips.toAway.name == "ano_d_to_r09b")
        #expect(clips.fromAway == nil, "there is no clip back from away without a frame yet")
    }

    @Test("the frame clips are used by plans only, the walk out any time")
    func frameUse() {
        for clip in [clips.takeDown, clips.carryOut, clips.carryIn, clips.hang] {
            #expect(clip.frameUse == .carry, "\(clip.name)")
        }
        #expect(clips.toAway.frameUse == .none)
    }

    @Test("without any of the frame clips there is no wall frame")
    func missingClips() {
        #expect(WallFrameClips.motion2(anoClipGraph.onlyAvailable { $0 != "ano_r18c_to_r19" }) == nil)
        #expect(WallFrameClips.motion2(ClipGraph([])) == nil)
    }

    @Test("hanging the first photo puts it on the wall when the hang clip ends")
    func firstHang() {
        let carrying = WallFrame().onClipStarted(clips.carryIn, clips, incoming: "a")
        #expect(carrying == WallFrame(carried: "a"))
        #expect(carrying.onClipFinished(clips.carryIn, clips) == WallFrame(carried: "a"))
        #expect(carrying.onClipStarted(clips.hang, clips, incoming: "a").onClipFinished(clips.hang, clips) == WallFrame(hung: "a"))
    }

    @Test("a swap carries the old photo out and the new one in")
    func swap() {
        let swapped = [clips.takeDown, clips.carryOut, clips.carryIn, clips.hang]
            .reduce(WallFrame(hung: "a")) { frame, clip in frame.after(clip, clips, incoming: "b") }
        #expect(swapped == WallFrame(hung: "b"))
        #expect(WallFrame(hung: "a").onClipStarted(clips.takeDown, clips, incoming: "b") == WallFrame(carried: "a"))
        #expect(WallFrame(carried: "a").after(clips.carryOut, clips, incoming: "b") == WallFrame())
    }

    @Test("other clips leave the frame alone")
    func otherClips() {
        #expect(WallFrame(hung: "a").after(graphClip("ano_d_to_r10"), clips, incoming: "b") == WallFrame(hung: "a"))
        #expect(WallFrame(hung: "a").after(clips.toAway, clips, incoming: "b") == WallFrame(hung: "a"))
    }

    @Test("a cut drops a carried frame and keeps a hung one")
    func cut() {
        #expect(WallFrame(carried: "a").onCut() == WallFrame())
        #expect(WallFrame(hung: "b").onCut() == WallFrame(hung: "b"))
    }

    @Test("clips must fit together")
    func mustFit() {
        #expect(WallFrameClips(takeDown: clips.carryIn, carryOut: clips.carryOut, carryIn: clips.carryIn, hang: clips.hang, toAway: clips.toAway) == nil)
        let wrongBack = AnoClip(from: .awayChairLeft, to: .tea, name: "x")
        #expect(WallFrameClips(takeDown: clips.takeDown, carryOut: clips.carryOut, carryIn: clips.carryIn, hang: clips.hang, toAway: clips.toAway, fromAway: wrongBack) == nil)
    }

    @Test("the hung photo's id is remembered in user defaults")
    func userDefaultsStore() throws {
        let suite = "room-tests-\(UInt32.random(in: 0...UInt32.max))"
        let defaults = try #require(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = UserDefaultsHungPhotoStore(defaults: defaults)
        #expect(store.load() == nil)
        store.save("p1")
        #expect(UserDefaultsHungPhotoStore(defaults: defaults).load() == "p1")
        store.save(nil)
        #expect(store.load() == nil)
        defaults.set("  ", forKey: UserDefaultsHungPhotoStore.key)
        #expect(store.load() == nil, "a blank id is none")
    }
}

@Suite("WallFrameSchedule")
struct WallFrameScheduleTests {
    private let clips = motion2WallClips

    @Test("the plans for the photos on hand")
    func plans() {
        #expect(nextFramePlan(WallFrame(), photoIds: [], clips: clips) == nil)
        #expect(nextFramePlan(WallFrame(), photoIds: ["new", "old"], clips: clips) == FramePlan(clips: [clips.toAway, clips.carryIn, clips.hang], incoming: "new"))
        #expect(nextFramePlan(WallFrame(hung: "a"), photoIds: ["a"], clips: clips) == nil, "with one photo already hung, it stays")
        #expect(nextFramePlan(WallFrame(hung: "a"), photoIds: ["a", "b", "c"], clips: clips) == FramePlan(clips: [clips.takeDown, clips.carryOut, clips.carryIn, clips.hang], incoming: "b"))
        #expect(nextFramePlan(WallFrame(hung: "c"), photoIds: ["a", "b", "c"], clips: clips)?.incoming == "a")
        #expect(nextFramePlan(WallFrame(hung: "a"), photoIds: ["b"], clips: clips)?.incoming == "b", "a removed photo is replaced even if only one is left")
        #expect(nextFramePlan(WallFrame(hung: "a"), photoIds: [], clips: clips) == nil, "no clip back from away")
    }

    @Test("without photos the frame is taken away when it can be")
    func takeAway() throws {
        let back = AnoClip(from: .awayChairLeft, to: .idle, name: "ano_r09b_to_d")
        let withBack = try #require(WallFrameClips(takeDown: clips.takeDown, carryOut: clips.carryOut, carryIn: clips.carryIn, hang: clips.hang, toAway: clips.toAway, fromAway: back))
        #expect(nextFramePlan(WallFrame(hung: "a"), photoIds: [], clips: withBack) == FramePlan(clips: [clips.takeDown, clips.carryOut, back], incoming: nil))
    }

    @Test("a frame change waits for rest at the desk, by day, with no note being written")
    func mayStart() {
        let director = AnoDirector()
        let resting = director.value
        #expect(mayStartFramePlan(resting, night: false, writing: false))
        #expect(!mayStartFramePlan(resting, night: true, writing: false))
        #expect(!mayStartFramePlan(resting, night: false, writing: true))
        director.request(.writeLetter)
        #expect(!mayStartFramePlan(director.value, night: false, writing: false))
        var elsewhere = resting
        elsewhere.playing = anoClipGraph.hold(of: .tea)!
        elsewhere.target = .tea
        #expect(!mayStartFramePlan(elsewhere, night: false, writing: false))
    }

    @Test("swap intervals are 5 to 10 minutes")
    func intervals() {
        var random = SystemRandomNumberGenerator()
        for _ in 0..<100 {
            #expect((frameSwapMinMillis...frameSwapMaxMillis).contains(frameSwapIntervalMillis(using: &random)))
        }
    }

    private func schedule(
        _ director: AnoDirector,
        photos: RoomSignal<[String]>,
        frame: RoomSignal<WallFrame>,
        scheduler: FakeRoomScheduler,
        start: @escaping (FramePlan) -> Bool
    ) -> WallFrameSchedule {
        WallFrameSchedule(
            director: director,
            photoIds: { photos.value },
            frame: frame,
            watching: [photos],
            clips: clips,
            allowed: { mayStartFramePlan($0, night: false, writing: false) },
            start: { plan, done in done(start(plan)) },
            nextInterval: { 300_000 },
            scheduler: scheduler
        )
    }

    @Test("the schedule hangs at once, then swaps after the interval")
    func hangThenSwap() {
        let director = AnoDirector()
        let scheduler = FakeRoomScheduler()
        let photos = RoomSignal(["a", "b"])
        let frame = RoomSignal(WallFrame())
        var started: [FramePlan] = []
        let running = schedule(director, photos: photos, frame: frame, scheduler: scheduler) { plan in
            started.append(plan)
            frame.set(WallFrame(hung: plan.incoming))
            return true
        }
        running.run()
        #expect(started.map(\.incoming) == ["a"])
        scheduler.advance(by: 299_000)
        #expect(started.count == 1)
        scheduler.advance(by: 2_000)
        #expect(started.map(\.incoming) == ["a", "b"])
        running.cancel()
    }

    @Test("with a first wait, nothing starts before it has passed")
    func firstWait() {
        let director = AnoDirector()
        let scheduler = FakeRoomScheduler()
        var started: [FramePlan] = []
        let running = schedule(director, photos: RoomSignal(["a", "b"]), frame: RoomSignal(WallFrame(hung: "a")), scheduler: scheduler) { plan in
            started.append(plan)
            return true
        }
        running.run(initialWaitMillis: 420_000)
        scheduler.advance(by: 419_000)
        #expect(started.isEmpty, "a swap is due, but the first wait has not passed")
        scheduler.advance(by: 2_000)
        #expect(started.map(\.incoming) == ["b"])
        running.cancel()
    }

    @Test("the schedule waits while she is busy")
    func waitsWhileBusy() {
        let director = AnoDirector()
        let scheduler = FakeRoomScheduler()
        director.request(.tea)
        var started: [FramePlan] = []
        let running = schedule(director, photos: RoomSignal(["a"]), frame: RoomSignal(WallFrame()), scheduler: scheduler) { plan in
            started.append(plan)
            return true
        }
        running.run()
        #expect(started.isEmpty)
        director.request(.idle)
        #expect(started.isEmpty, "not resting yet")
        director.playUntilRest()
        #expect(started.map(\.incoming) == ["a"])
        running.cancel()
    }

    @Test("a plan that could not start is tried again shortly")
    func retry() {
        let director = AnoDirector()
        let scheduler = FakeRoomScheduler()
        var attempts = 0
        let running = schedule(director, photos: RoomSignal(["a"]), frame: RoomSignal(WallFrame()), scheduler: scheduler) { _ in
            attempts += 1
            return false
        }
        running.run()
        #expect(attempts == 1)
        scheduler.advance(by: framePlanRetryMillis + 1)
        #expect(attempts == 2)
        running.cancel()
        scheduler.advance(by: framePlanRetryMillis + 1)
        #expect(attempts == 2, "nothing after cancel")
    }
}
