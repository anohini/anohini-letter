import os

/// Wall-clock view of what the camera has seen, for rules such as the late wake-up notice.
public struct MotionSnapshot: Equatable, Sendable {
    /// When the camera first delivered an analyzed frame in this process; nil if never.
    public let observingSinceMillis: Int64?
    /// When non-AI motion was last detected; nil if never in this process.
    public let lastMotionAtMillis: Int64?

    public init(observingSinceMillis: Int64?, lastMotionAtMillis: Int64?) {
        self.observingSinceMillis = observingSinceMillis
        self.lastMotionAtMillis = lastMotionAtMillis
    }
}

/// Records motion timestamps from the frame analyzer without coupling it to Firestore or
/// any rule (port of Android's `MotionActivity`). Written on the camera queue, read
/// anywhere. Thread-safe.
public final class MotionActivity: Sendable {
    private let wallClock: @Sendable () -> Int64
    private let current = OSAllocatedUnfairLock(initialState: MotionSnapshot(observingSinceMillis: nil, lastMotionAtMillis: nil))

    public init(wallClock: @escaping @Sendable () -> Int64 = { currentTimeMillis() }) {
        self.wallClock = wallClock
    }

    public func snapshot() -> MotionSnapshot {
        current.withLock { $0 }
    }

    public func onFrameObserved() {
        let now = wallClock()
        current.withLock { snapshot in
            guard snapshot.observingSinceMillis == nil else { return }
            snapshot = MotionSnapshot(observingSinceMillis: now, lastMotionAtMillis: snapshot.lastMotionAtMillis)
        }
    }

    public func onMotion() {
        let now = wallClock()
        current.withLock { snapshot in
            snapshot = MotionSnapshot(observingSinceMillis: snapshot.observingSinceMillis ?? now, lastMotionAtMillis: now)
        }
    }
}
