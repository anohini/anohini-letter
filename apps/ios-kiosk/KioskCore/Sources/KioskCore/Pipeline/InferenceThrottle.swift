import os

/// Release value (Android `BuildConfig.CAPTION_INTERVAL_MILLIS`): one motion caption per 5 minutes.
public let defaultCaptionIntervalMillis: Int64 = 5 * 60 * 1_000

/// Debug value: one motion caption per minute.
public let debugCaptionIntervalMillis: Int64 = 60 * 1_000

/// Allows at most one inference attempt per `intervalMillis` (port of Android's
/// `InferenceThrottle`). Counts attempts, not successes: a failed caption still uses up
/// the slot, so failures can never cause retry loops. Denied calls do not move the window.
public final class InferenceThrottle: Sendable {
    private let intervalMillis: Int64
    private let clock: @Sendable () -> Int64
    private let lastAttemptAtMillis = OSAllocatedUnfairLock<Int64?>(initialState: nil)

    public init(intervalMillis: Int64, clock: @escaping @Sendable () -> Int64) {
        self.intervalMillis = intervalMillis
        self.clock = clock
    }

    public func tryAcquire() -> Bool {
        let now = clock()
        return lastAttemptAtMillis.withLock { last in
            if let previous = last, now - previous < intervalMillis { return false }
            last = now
            return true
        }
    }
}
