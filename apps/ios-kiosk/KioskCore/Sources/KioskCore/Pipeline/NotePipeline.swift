/// Where this caption's send decision comes from.
public enum ChangeCheckMode: Sendable {
    /// After captioning: the NEW / SAME text check (on device when the model is available).
    case text
    /// Before captioning: the frame is compared with the last sent one on the device, so an
    /// unchanged room costs no cloud call (where no on-device model is available).
    case scene
}

/// The frame-based change check (Vision on iOS). Keeps only what it needs of the last
/// *sent* frame. One caption is in flight at a time (the capture gate), so "the last
/// compared frame" is always the one being written.
public protocol SceneChangeGate<Frame>: Sendable {
    associatedtype Frame: Sendable
    /// Compares `frame` with the frame of the last sent caption and remembers what it saw.
    func compare(_ frame: Frame) async -> SceneComparison
    /// The last compared frame was sent: it becomes the one to compare with.
    func commitLastCompared()
}

/// One note: the caption written (nil when the scene check said SAME before captioning a
/// motion frame) and the send decision.
public struct NoteResult: Equatable, Sendable {
    public let entry: CaptionEntry?
    public let outcome: SendOutcome
    /// The scene check's comparison, when it ran (for the log and the debug line).
    public let scene: SceneComparison?

    public init(entry: CaptionEntry?, outcome: SendOutcome, scene: SceneComparison? = nil) {
        self.entry = entry
        self.outcome = outcome
        self.scene = scene
    }
}

/// Frame -> (scene check) -> caption -> (text check) -> send decision. Records sent captions
/// in the send policy; the caller uploads `entry` when `outcome.send`. The frame is only
/// passed through and is dropped when `write` returns.
public struct NotePipeline<Frame: Sendable>: Sendable {
    private let caption: @Sendable (Frame) async throws -> CaptionResult
    private let textCheck: any ChangeChecker
    private let sceneGate: (any SceneChangeGate<Frame>)?
    private let mode: @Sendable () -> ChangeCheckMode
    private let sendPolicy: SendPolicy
    private let newId: @Sendable () -> String

    public init(
        caption: @escaping @Sendable (Frame) async throws -> CaptionResult,
        textCheck: any ChangeChecker,
        sceneGate: (any SceneChangeGate<Frame>)?,
        mode: @escaping @Sendable () -> ChangeCheckMode,
        sendPolicy: SendPolicy,
        newId: @escaping @Sendable () -> String
    ) {
        self.caption = caption
        self.textCheck = textCheck
        self.sceneGate = sceneGate
        self.mode = mode
        self.sendPolicy = sendPolicy
        self.newId = newId
    }

    /// `onWritingStarted` is awaited right before the caption is written (not when the scene
    /// check skips it), so Ano only picks up the pen for a note that is written, and always
    /// before she hears that it finished.
    public func write(
        frame: Frame,
        reason: CaptureReason,
        capturedAtMillis: Int64,
        onWritingStarted: @Sendable () async -> Void = {}
    ) async throws -> NoteResult {
        if let gate = sceneGate, mode() == .scene {
            return try await writeWithScene(frame, gate: gate, reason: reason, capturedAtMillis: capturedAtMillis, onWritingStarted: onWritingStarted)
        }
        await onWritingStarted()
        let entry = try await caption(frame).toEntry(id: newId(), capturedAtMillis: capturedAtMillis)
        let outcome = try await textCheck.decide(reason: reason, lastSentText: sendPolicy.lastSentText(), current: entry.text)
        if outcome.send { sendPolicy.recordSent(entry.text) }
        return NoteResult(entry: entry, outcome: outcome)
    }

    private func writeWithScene(
        _ frame: Frame,
        gate: any SceneChangeGate<Frame>,
        reason: CaptureReason,
        capturedAtMillis: Int64,
        onWritingStarted: @Sendable () async -> Void
    ) async throws -> NoteResult {
        // A heartbeat compares too, so the next motion compares with the heartbeat frame.
        let scene = await gate.compare(frame)
        let decided = reason == .heartbeat ? SendOutcome.heartbeat : scene.outcome
        if decided == .same && reason == .motion {
            return NoteResult(entry: nil, outcome: .same, scene: scene)
        }
        await onWritingStarted()
        let entry = try await caption(frame).toEntry(id: newId(), capturedAtMillis: capturedAtMillis)
        let outcome = identicalToLastSent(entry.text, decided) ? SendOutcome.identical : decided
        if outcome.send {
            sendPolicy.recordSent(entry.text)
            gate.commitLastCompared()
        }
        return NoteResult(entry: entry, outcome: outcome, scene: scene)
    }

    /// The text check's cheap pre-check, kept in scene mode: the same words are not sent twice.
    private func identicalToLastSent(_ text: String, _ outcome: SendOutcome) -> Bool {
        guard outcome.send, outcome != .heartbeat, let last = sendPolicy.lastSentText() else { return false }
        return normalizeForComparison(last) == normalizeForComparison(text)
    }
}
