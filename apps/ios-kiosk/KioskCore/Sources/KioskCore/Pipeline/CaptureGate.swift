import os

/// Decides whether a camera frame may start a caption (port of Android's `CaptureGate`).
///
/// - Only one caption is in flight at a time; `finish()` must be called when it ends
///   (success or failure), after the send decision.
/// - Motion-triggered captures must pass the `policy` minimum send interval, then the
///   `throttle`. A capture blocked by the policy does not use up the throttle.
/// - A heartbeat capture runs when the `policy` says one is due, bypassing both.
/// - A forced capture ("Caption now") bypasses both and does not use up the throttle.
///
/// Thread-safe: read on the camera queue, finished from the caption task.
public final class CaptureGate: Sendable {
    private struct Flags: Sendable {
        var inFlight = false
        var forcedRequested = false
    }

    private let throttle: InferenceThrottle
    private let policy: SendPolicy
    private let flags = OSAllocatedUnfairLock(initialState: Flags())

    public init(throttle: InferenceThrottle, policy: SendPolicy) {
        self.throttle = throttle
        self.policy = policy
    }

    public var isInFlight: Bool {
        flags.withLock { $0.inFlight }
    }

    public func requestForced() {
        flags.withLock { $0.forcedRequested = true }
    }

    public func tryBeginForced() -> Bool {
        flags.withLock { flags in
            guard flags.forcedRequested, !flags.inFlight else { return false }
            flags.forcedRequested = false
            flags.inFlight = true
            return true
        }
    }

    public func tryBeginHeartbeat() -> Bool {
        guard policy.isHeartbeatDue(), tryBeginInFlight() else { return false }
        policy.recordHeartbeatAttempt()
        return true
    }

    public func tryBeginOnMotion() -> Bool {
        guard policy.allowsMotionCapture(), tryBeginInFlight() else { return false }
        if throttle.tryAcquire() { return true }
        finish()
        return false
    }

    public func finish() {
        flags.withLock { $0.inFlight = false }
    }

    private func tryBeginInFlight() -> Bool {
        flags.withLock { flags in
            guard !flags.inFlight else { return false }
            flags.inFlight = true
            return true
        }
    }
}
