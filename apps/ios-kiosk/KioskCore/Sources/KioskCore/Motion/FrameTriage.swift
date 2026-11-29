/// Frames are compared at most this often, so slow movement still adds up to a change.
public let motionSampleIntervalMillis: Int64 = 250

/// What to do with one camera frame.
public enum FrameAction: Equatable, Sendable {
    /// Nothing: the frame is dropped.
    case skip
    /// Caption this frame. The gate is now in flight; the caller must `finish()` it.
    case caption(CaptureReason)
}

/// What the frame analyzer reports besides captures: a number per sampled frame, never the
/// picture.
public struct FrameObservers: Sendable {
    public let onFrameObserved: @Sendable () -> Void
    public let onMotion: @Sendable () -> Void
    public let onLuma: @Sendable (Float) -> Void

    public init(
        onFrameObserved: @escaping @Sendable () -> Void = {},
        onMotion: @escaping @Sendable () -> Void = {},
        onLuma: @escaping @Sendable (Float) -> Void = { _ in }
    ) {
        self.onFrameObserved = onFrameObserved
        self.onMotion = onMotion
        self.onLuma = onLuma
    }
}

/// The decision part of Android's `MotionAnalyzer`: non-AI motion detection on the luma
/// plane, then the capture gate. For each frame, in order: skip while a caption is in
/// flight (and start from a fresh reference afterwards), a forced capture, a due
/// heartbeat, then (at most every 250 ms) luma sampling for the room's light and motion,
/// and a motion capture if the gate admits it.
///
/// Not thread-safe: call from one serial queue (the camera's).
public final class FrameTriage {
    private let gate: CaptureGate
    private let detector: MotionDetector
    private let observers: FrameObservers
    private let sampleIntervalMillis: Int64
    private var state = MotionState()
    private var lastSampleAtMillis: Int64?

    public init(
        gate: CaptureGate,
        observers: FrameObservers = FrameObservers(),
        detector: MotionDetector = MotionDetector(),
        sampleIntervalMillis: Int64 = motionSampleIntervalMillis
    ) {
        self.gate = gate
        self.observers = observers
        self.detector = detector
        self.sampleIntervalMillis = sampleIntervalMillis
    }

    /// `luma` is read only when the frame is sampled; nil (unreadable frame) skips it.
    public func handle(nowMillis: Int64, luma: () -> LumaFrame?) -> FrameAction {
        if gate.isInFlight {
            state = state.withoutReference()
            return .skip
        }
        if gate.tryBeginForced() { return .caption(.manual) }
        if gate.tryBeginHeartbeat() { return .caption(.heartbeat) }
        if let last = lastSampleAtMillis, nowMillis - last < sampleIntervalMillis { return .skip }
        lastSampleAtMillis = nowMillis
        guard let frame = luma() else { return .skip }
        observers.onFrameObserved()
        observers.onLuma(frame.meanLuma)
        let decision = detector.evaluate(state: state, frame: frame, nowMillis: nowMillis)
        state = decision.state
        guard decision.motion else { return .skip }
        observers.onMotion()
        return gate.tryBeginOnMotion() ? .caption(.motion) : .skip
    }
}
