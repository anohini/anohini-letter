import os

/// A failing on-device model is skipped for this long before it is tried again (as on Android).
public let onDeviceTierCooldownMillis: Int64 = 30 * 60 * 1_000

/// Remembers which generation tiers failed recently, keyed by tier name (port of Android's
/// `TierCooldown`). One instance is shared by captioning and the change check, so both
/// follow the same processing route. Thread-safe.
public final class TierCooldown: Sendable {
    private let cooldownMillis: Int64
    private let clock: @Sendable () -> Int64
    private let failedAtMillis = OSAllocatedUnfairLock(initialState: [String: Int64]())

    public init(cooldownMillis: Int64 = onDeviceTierCooldownMillis, clock: @escaping @Sendable () -> Int64) {
        self.cooldownMillis = cooldownMillis
        self.clock = clock
    }

    public func isCoolingDown(_ tierName: String) -> Bool {
        let now = clock()
        return failedAtMillis.withLock { failures in
            guard let failedAt = failures[tierName] else { return false }
            return now - failedAt < cooldownMillis
        }
    }

    public func markFailed(_ tierName: String) {
        let now = clock()
        failedAtMillis.withLock { $0 = $0.merging([tierName: now]) { _, new in new } }
    }

    public func markSucceeded(_ tierName: String) {
        failedAtMillis.withLock { $0 = $0.filter { $0.key != tierName } }
    }

    /// Forgets every failure, e.g. when the kiosk comes back to the foreground.
    public func clear() {
        failedAtMillis.withLock { $0 = [:] }
    }
}
