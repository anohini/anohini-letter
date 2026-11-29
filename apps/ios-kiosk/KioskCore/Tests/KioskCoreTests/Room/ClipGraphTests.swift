import Testing
@testable import KioskCore

@Suite("ClipGraph")
struct ClipGraphTests {
    private let graph = anoClipGraph

    private func route(_ from: AnoPose, _ to: AnoPose) -> [String] {
        graph.route(from: from, to: to).map(\.name)
    }

    @Test("the graph holds all 32 motion-2 clips, each name once")
    func allClips() {
        #expect(graph.clips.count == 32)
        #expect(Set(graph.clips.map(\.name)).count == graph.clips.count)
    }

    @Test("clip names are valid resource names")
    func names() {
        for clip in graph.clips {
            #expect(clip.name.allSatisfy { $0.isLowercase || $0.isNumber || $0 == "_" }, "\(clip.name)")
            #expect(clip.name.first?.isLowercase == true)
        }
    }

    @Test("a menu pose has a hold clip exactly when it is holdable")
    func holds() {
        for pose in AnoPose.allCases where pose.inMenu {
            #expect((graph.hold(of: pose) != nil) == pose.holdable, "\(pose)")
        }
    }

    @Test("idle is the hold of the default pose")
    func idleHold() {
        #expect(graph.hold(of: .idle)?.name == "ano_idle")
    }

    @Test("every menu pose can be reached from idle and can return to idle")
    func menuReachable() {
        let withPhotoHung: (AnoClip) -> Bool = { $0.frameUse != .carry }
        for pose in AnoPose.allCases where pose.inMenu && pose != .idle {
            #expect(!graph.route(from: .idle, to: pose, usable: withPhotoHung).isEmpty, "\(pose)")
            #expect(!graph.route(from: pose, to: .idle, usable: withPhotoHung).isEmpty, "\(pose)")
        }
    }

    @Test("idle to nap is one clip; nap to tea goes through idle")
    func routes() {
        #expect(route(.idle, .nap) == ["ano_d_to_r08"])
        #expect(route(.nap, .tea) == ["ano_r08_to_d", "ano_d_to_r10"])
    }

    @Test("letter done is the posting motion, not a pose with clips")
    func letterDoneMotion() {
        #expect(graph.motion(of: .letterDone)?.map(\.name) == ["ano_r04_post_to_d"])
        #expect(graph.clips.allSatisfy { $0.from != .letterDone && $0.to != .letterDone })
        #expect(graph.motion(of: .writeLetter) == nil)
    }

    @Test("the posting clip goes from writing to idle in 10 s and is never on a route")
    func postingClip() {
        let post = graphClip("ano_r04_post_to_d")
        #expect(post.from == .writeLetter)
        #expect(post.to == .idle)
        #expect(post.frameCount == 241)
        #expect(post.planOnly)
        #expect(route(.writeLetter, .idle) == ["ano_r04_to_d"])
        let withoutPenDown = graph.onlyAvailable { $0 != "ano_r04_to_d" }
        #expect(withoutPenDown.route(from: .writeLetter, to: .idle).isEmpty)
    }

    @Test("without the posting clip there is no posting motion")
    func noPostingClip() {
        #expect(graph.onlyAvailable { $0 != "ano_r04_post_to_d" }.motion(of: .letterDone) == nil)
        #expect(graph.onlyAvailable { _ in true }.motion(of: .letterDone)?.map(\.name) == ["ano_r04_post_to_d"])
    }

    @Test("the 5 s clips have 121 frames, the 10 s ones 241")
    func frameCounts() {
        let tenSeconds: Set = ["ano_r04_post_to_d", "ano_d_to_r21", "ano_r21_to_r22", "ano_r22_to_r23", "ano_dnight_to_r17"]
        for clip in graph.clips {
            #expect(clip.frameCount == (tenSeconds.contains(clip.name) ? 241 : 121), "\(clip.name)")
        }
    }

    @Test("step out goes to the empty room and back")
    func stepOut() {
        #expect(route(.idle, .away) == ["ano_d_to_r09"])
        #expect(graph.hold(of: .away)?.name == "ano_r09_hold")
        #expect(route(.away, .idle) == ["ano_r09_to_d"])
    }

    @Test("a route to the same pose is empty")
    func samePose() {
        #expect(graph.route(from: .tea, to: .tea).isEmpty)
    }

    @Test("a new direct edge is used without other changes")
    func newEdge() {
        let extended = ClipGraph(graph.clips + [AnoClip(from: .nap, to: .tea, name: "ano_r08_to_r10")])
        #expect(extended.route(from: .nap, to: .tea).map(\.name) == ["ano_r08_to_r10"])
    }

    @Test("clips are found by name")
    func byName() {
        #expect(graph.clip(named: "ano_r10_to_d") == AnoClip(from: .tea, to: .idle, name: "ano_r10_to_d"))
        #expect(graph.clip(named: "nope") == nil)
    }

    @Test("routes never pass through clips that carry the frame")
    func noCarryOnRoutes() {
        #expect(graph.route(from: .idle, to: .awayChairLeft).map(\.name) == ["ano_d_to_r09b"])
        #expect(graph.route(from: .awayChairLeft, to: .idle).isEmpty)
    }

    @Test("the night and morning clips")
    func nightAndMorning() {
        #expect(nightClip.name == "ano_dnight_to_r17")
        #expect(nightClip.from == .dNight && nightClip.to == .nightEmpty)
        #expect(nightClip.frameCount == 241)
        #expect(morningClip.name == "ano_r09_to_d")
        #expect(morningClip.from == .away)
    }

    @Test("the night clip is the night desk's only way out, and the only way into the night room")
    func nightClipOnlyExit() {
        #expect(graph.clips.filter { $0.from == .dNight } == [nightClip])
        #expect(graph.clips.filter { $0.to == .dNight || $0.to == .nightEmpty } == [nightClip])
        #expect(route(.dNight, .nightEmpty) == ["ano_dnight_to_r17"])
    }

    @Test("the night poses are night, hold the room, and are not in the menu")
    func nightPoses() {
        for pose in [AnoPose.dNight, .nightEmpty] {
            #expect(pose.isNight, "\(pose)")
            #expect(pose.holdable, "\(pose)")
            #expect(!pose.inMenu, "\(pose)")
            #expect(graph.hold(of: pose) == nil, "\(pose)")
        }
        #expect(AnoPose.allCases.filter(\.isNight) == [.dNight, .nightEmpty])
        // Nothing leads from the night back into the day: only the morning's cut does.
        #expect(graph.route(from: .nightEmpty, to: .idle).isEmpty)
        #expect(graph.route(from: .idle, to: .dNight).isEmpty)
    }

    @Test("reading by the lamp (r15) is retired")
    func r15Retired() {
        #expect(graph.clip(named: "ano_r15_to_r17") == nil)
        #expect(!AnoPose.allCases.contains { $0.keyframe == "r15" })
    }
}
