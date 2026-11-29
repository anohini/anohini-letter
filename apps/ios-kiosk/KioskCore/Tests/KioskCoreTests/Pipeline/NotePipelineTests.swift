import os
import Testing
@testable import KioskCore

@Suite("Scene change")
struct SceneChangeTests {
    private let one = SceneSignature(peopleCount: 1, postures: [.sitting])

    @Test("postures from shoulders, hips and knees")
    func postures() {
        let hips = JointPoint(x: 100, y: 100)
        #expect(classifyPosture(shoulders: JointPoint(x: 100, y: 200), hips: hips, knees: JointPoint(x: 180, y: 95)) == .sitting)
        #expect(classifyPosture(shoulders: JointPoint(x: 100, y: 200), hips: hips, knees: JointPoint(x: 110, y: 20)) == .standing)
        #expect(classifyPosture(shoulders: JointPoint(x: 220, y: 110), hips: hips, knees: nil) == .lying)
        #expect(classifyPosture(shoulders: JointPoint(x: 100, y: 200), hips: hips, knees: nil) == nil)
        #expect(classifyPosture(shoulders: nil, hips: hips, knees: hips) == nil)
    }

    @Test("a change in the number of people is NEW, whatever the distance")
    func people() {
        let result = compareScenes(previous: one, current: SceneSignature(peopleCount: 0, postures: []), distance: 0.01)
        #expect(result == .changed("people 1 -> 0"))
        #expect(result.outcome == .new)
    }

    @Test("a known posture change is NEW; an unknown posture is ignored")
    func posture() {
        let standing = SceneSignature(peopleCount: 1, postures: [.standing])
        #expect(compareScenes(previous: one, current: standing, distance: 0.01) == .changed("posture sitting -> standing"))
        let unknown = SceneSignature(peopleCount: 1, postures: [nil])
        #expect(compareScenes(previous: one, current: unknown, distance: 0.01).outcome == .same)
    }

    @Test("otherwise the feature print distance decides; no print means unavailable")
    func distance() {
        #expect(compareScenes(previous: one, current: one, distance: 0.2, threshold: 0.5) == .unchanged("distance 0.200 (threshold 0.500)"))
        #expect(compareScenes(previous: one, current: one, distance: 0.5, threshold: 0.5).outcome == .new)
        #expect(compareScenes(previous: one, current: one, distance: nil) == .unavailable("no feature print"))
        #expect(SceneComparison.unavailable("x").outcome == .checkFailed)
        #expect(SceneComparison.firstFrame.outcome == .first)
        #expect(SceneComparison.firstFrame.detail == "first frame")
    }
}

/// A scene gate driven by the test: returns the queued comparisons in order.
final class FakeSceneGate: SceneChangeGate {
    typealias Frame = String
    private let state = OSAllocatedUnfairLock(initialState: (queue: [SceneComparison](), compared: [String](), committed: [String]()))

    init(_ comparisons: [SceneComparison]) {
        state.withLock { $0.queue = comparisons }
    }

    var compared: [String] { state.withLock { $0.compared } }
    var committed: [String] { state.withLock { $0.committed } }

    func compare(_ frame: String) async -> SceneComparison {
        state.withLock { current in
            current.compared.append(frame)
            return current.queue.isEmpty ? .unavailable("empty") : current.queue.removeFirst()
        }
    }

    func commitLastCompared() {
        state.withLock { current in current.committed.append(current.compared.last ?? "") }
    }
}

@Suite("NotePipeline")
struct NotePipelineTests {
    private let policy = SendPolicy(minSendIntervalMillis: 0, heartbeatIntervalMillis: 3_600_000, clock: { 0 })

    private func pipeline(
        mode: ChangeCheckMode,
        gate: FakeSceneGate?,
        textAnswer: String? = "NEW",
        captions: TierLog = TierLog(),
        text: String = "Someone seems to be reading."
    ) -> NotePipeline<String> {
        NotePipeline(
            caption: { frame in
                captions.record(frame)
                return CaptionResult(text: text, source: .inCloud)
            },
            textCheck: CaptionChangeCheck(model: StubTextModel(.text(textAnswer))),
            sceneGate: gate,
            mode: { mode },
            sendPolicy: policy,
            newId: { "id-1" }
        )
    }

    @Test("text mode: caption, then the text check; the first is sent and recorded")
    func textMode() async throws {
        let started = TierLog()
        let result = try await pipeline(mode: .text, gate: nil).write(frame: "f1", reason: .motion, capturedAtMillis: 7) { started.record("pen") }
        #expect(result == NoteResult(entry: CaptionEntry(id: "id-1", capturedAtMillis: 7, text: "Someone seems to be reading.", source: .inCloud), outcome: .first))
        #expect(policy.lastSentText() == "Someone seems to be reading.")
        #expect(started.names == ["pen"])
    }

    @Test("text mode: the model's SAME keeps the caption on the kiosk only")
    func textSame() async throws {
        policy.recordSent("Someone seems to be cooking.")
        let result = try await pipeline(mode: .text, gate: FakeSceneGate([]), textAnswer: "SAME").write(frame: "f", reason: .motion, capturedAtMillis: 0)
        #expect(result.outcome == .same)
        #expect(result.entry != nil)
        #expect(policy.lastSentText() == "Someone seems to be cooking.")
    }

    @Test("scene mode: an unchanged room on motion is not captioned at all")
    func sceneSameSkipsCaption() async throws {
        let captions = TierLog()
        let started = TierLog()
        let gate = FakeSceneGate([.unchanged("distance 0.1")])
        let result = try await pipeline(mode: .scene, gate: gate, captions: captions).write(frame: "f", reason: .motion, capturedAtMillis: 0) { started.record("pen") }
        #expect(result == NoteResult(entry: nil, outcome: .same, scene: .unchanged("distance 0.1")))
        #expect(captions.names.isEmpty)
        #expect(started.names.isEmpty)
        #expect(gate.committed.isEmpty)
    }

    @Test("scene mode: a changed room is captioned, sent, and becomes the reference")
    func sceneNew() async throws {
        let gate = FakeSceneGate([.changed("people 0 -> 1")])
        let result = try await pipeline(mode: .scene, gate: gate).write(frame: "f2", reason: .motion, capturedAtMillis: 0)
        #expect(result.outcome == .new)
        #expect(result.entry?.text == "Someone seems to be reading.")
        #expect(gate.committed == ["f2"])
        #expect(policy.lastSentText() == "Someone seems to be reading.")
    }

    @Test("scene mode: a manual capture of an unchanged room is captioned but not sent")
    func sceneManualSame() async throws {
        let captions = TierLog()
        let gate = FakeSceneGate([.unchanged("distance 0.1")])
        let result = try await pipeline(mode: .scene, gate: gate, captions: captions).write(frame: "f", reason: .manual, capturedAtMillis: 0)
        #expect(result.outcome == .same)
        #expect(result.entry != nil)
        #expect(captions.names == ["f"])
        #expect(gate.committed.isEmpty)
    }

    @Test("scene mode: a heartbeat is always sent and compared, so it becomes the reference")
    func sceneHeartbeat() async throws {
        let gate = FakeSceneGate([.unchanged("distance 0.1")])
        let result = try await pipeline(mode: .scene, gate: gate).write(frame: "hb", reason: .heartbeat, capturedAtMillis: 0)
        #expect(result.outcome == .heartbeat)
        #expect(gate.committed == ["hb"])
    }

    @Test("scene mode: the same words as the last sent note are not sent twice")
    func sceneIdentical() async throws {
        policy.recordSent("someone seems to be reading")
        let gate = FakeSceneGate([.changed("distance 0.9")])
        let result = try await pipeline(mode: .scene, gate: gate).write(frame: "f", reason: .motion, capturedAtMillis: 0)
        #expect(result.outcome == .identical)
        #expect(gate.committed.isEmpty)
    }

    @Test("scene mode: an unanalyzable frame is sent anyway (fail-open)")
    func sceneUnavailable() async throws {
        let gate = FakeSceneGate([.unavailable("no feature print")])
        let result = try await pipeline(mode: .scene, gate: gate).write(frame: "f", reason: .motion, capturedAtMillis: 0)
        #expect(result.outcome == .checkFailed)
        #expect(result.outcome.send)
    }

    @Test("text mode never runs the scene check, not even for a heartbeat")
    func textModeNoScene() async throws {
        let gate = FakeSceneGate([.unchanged("x")])
        let result = try await pipeline(mode: .text, gate: gate).write(frame: "f", reason: .heartbeat, capturedAtMillis: 0)
        #expect(result.outcome == .heartbeat)
        #expect(gate.compared.isEmpty)
    }

    @Test("a caption failure is thrown")
    func captionFailure() async {
        let failing = NotePipeline<String>(
            caption: { _ in throw TestFailure(message: "offline") },
            textCheck: CaptionChangeCheck(model: StubTextModel(.text("NEW"))),
            sceneGate: nil,
            mode: { .text },
            sendPolicy: policy,
            newId: { "x" }
        )
        await #expect(throws: TestFailure(message: "offline")) {
            try await failing.write(frame: "f", reason: .motion, capturedAtMillis: 0)
        }
    }
}

@MainActor
@Suite("NoteEventHub")
struct NoteEventHubTests {

    @Test("every listener gets the events sent after it subscribed")
    func fanOut() async {
        let hub = NoteEventHub()
        hub.send(.writingStarted)
        var first = hub.events().makeAsyncIterator()
        var second = hub.events().makeAsyncIterator()
        hub.send(.writingStarted)
        hub.send(.finished(sent: true))
        #expect(await first.next() == .writingStarted)
        #expect(await first.next() == .finished(sent: true))
        #expect(await second.next() == .writingStarted)
        #expect(hub.listenerCount == 2)
    }

    @Test("a listener that stops is dropped")
    func dropped() async {
        let hub = NoteEventHub()
        let task = Task { for await _ in hub.events() {} }
        await settle()
        #expect(hub.listenerCount == 1)
        task.cancel()
        #expect(await eventually { hub.listenerCount == 0 })
    }
}

@Suite("CaptionStatus")
struct CaptionStatusTests {
    private let entry = CaptionEntry(id: "a", capturedAtMillis: 1, text: "Someone seems to be reading.", source: .onDevice)

    @Test("a caption is added newest first, at most twenty, and clears the error")
    func captions() {
        let status = (0..<25).reduce(CaptionStatus().failed("boom")) { status, index in
            status.withCaption(CaptionEntry(id: "\(index)", capturedAtMillis: Int64(index), text: "t", source: .inCloud))
        }
        #expect(status.captions.count == maxKioskCaptions)
        #expect(status.lastCaption?.id == "24")
        #expect(status.lastError == nil)
    }

    @Test("the result sets the decision line, the scene line and the upload state")
    func result() {
        let sent = CaptionStatus().started().withCaption(entry).withResult(NoteResult(entry: entry, outcome: .new, scene: .changed("people 0 -> 1")), reason: .motion)
        #expect(!sent.isCaptioning)
        #expect(sent.lastSend == "MOTION: NEW (sent)")
        #expect(sent.lastScene == "people 0 -> 1")
        #expect(sent.upload == .waitingForHousehold)
        let kept = CaptionStatus().withResult(NoteResult(entry: nil, outcome: .same), reason: .manual)
        #expect(kept.lastSend == "MANUAL: SAME (not sent)")
        #expect(kept.lastScene == nil)
        #expect(kept.upload == .notSent(.same))
    }

    @Test("the debug line lists the hint or error, decisions, light and problems")
    func debugLine() {
        let status = CaptionStatus().withResult(NoteResult(entry: nil, outcome: .same, scene: .unchanged("distance 0.100")), reason: .motion).withUpload(.failed("denied"))
        let line = debugStatusLine(caption: status, light: RoomLightReading(meanLuma: 137, light: .bright), householdError: "offline", cameraError: nil, ids: "uid abc")
        #expect(line == "Debug: tap to caption the next frame | last MOTION: SAME (not sent) | scene distance 0.100 | light 137 (bright) | sync - offline | upload failed - denied | uid abc")
        let failed = debugStatusLine(caption: CaptionStatus().failed("boom"), light: RoomLightReading(), householdError: nil, cameraError: "off", ids: nil)
        #expect(failed == "Debug: last error - boom | light - | camera - off")
    }

    @Test("a sent note keeps its time and route")
    func sentNote() {
        #expect(CaptionStatus().withNoteSent(SentNote(atMillis: 5, source: .onDevice)).lastSent == SentNote(atMillis: 5, source: .onDevice))
    }
}
