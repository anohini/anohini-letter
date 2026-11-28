import os

/// Release values (Android `BuildConfig`): 10 minutes between sends, hourly heartbeat.
public let defaultMinSendIntervalMillis: Int64 = 10 * 60 * 1_000
public let defaultHeartbeatIntervalMillis: Int64 = 60 * 60 * 1_000

/// Debug values (Android debug `BuildConfig`): 1 minute, 5 minutes.
public let debugMinSendIntervalMillis: Int64 = 60 * 1_000
public let debugHeartbeatIntervalMillis: Int64 = 5 * 60 * 1_000

/// Timing half of the caption send policy (docs/decisions.md, "Caption send policy").
///
/// - Minimum send interval: no motion capture while the last sent caption is younger
///   than `minSendIntervalMillis`.
/// - Heartbeat: when nothing was sent (and no heartbeat was attempted) for
///   `heartbeatIntervalMillis`, a frame is captioned without motion.
///
/// State is in memory only: after a restart nothing has been sent, so the first caption
/// is always sent. Thread-safe. `clock` must be monotonic.
public final class SendPolicy: Sendable {
    private struct SentCaption: Sendable {
        let text: String
        let atMillis: Int64
    }

    private struct State: Sendable {
        let lastSent: SentCaption?
        let lastHeartbeatAtMillis: Int64?
    }

    private let minSendIntervalMillis: Int64
    private let heartbeatIntervalMillis: Int64
    private let clock: @Sendable () -> Int64
    private let startedAtMillis: Int64
    private let state = OSAllocatedUnfairLock(initialState: State(lastSent: nil, lastHeartbeatAtMillis: nil))

    public init(
        minSendIntervalMillis: Int64 = defaultMinSendIntervalMillis,
        heartbeatIntervalMillis: Int64 = defaultHeartbeatIntervalMillis,
        clock: @escaping @Sendable () -> Int64
    ) {
        self.minSendIntervalMillis = minSendIntervalMillis
        self.heartbeatIntervalMillis = heartbeatIntervalMillis
        self.clock = clock
        self.startedAtMillis = clock()
    }

    public func allowsMotionCapture() -> Bool {
        let now = clock()
        return state.withLock { current in
            guard let sent = current.lastSent else { return true }
            return now - sent.atMillis >= minSendIntervalMillis
        }
    }

    public func isHeartbeatDue() -> Bool {
        let now = clock()
        return state.withLock { current in
            let reference = max(
                current.lastSent?.atMillis ?? startedAtMillis,
                current.lastHeartbeatAtMillis ?? startedAtMillis
            )
            return now - reference >= heartbeatIntervalMillis
        }
    }

    /// A heartbeat attempt uses up the window even if captioning fails: no retry loops.
    public func recordHeartbeatAttempt() {
        let now = clock()
        state.withLock { current in
            current = State(lastSent: current.lastSent, lastHeartbeatAtMillis: now)
        }
    }

    public func recordSent(_ text: String) {
        let now = clock()
        state.withLock { current in
            current = State(lastSent: SentCaption(text: text, atMillis: now), lastHeartbeatAtMillis: current.lastHeartbeatAtMillis)
        }
    }

    public func lastSentText() -> String? {
        state.withLock { $0.lastSent?.text }
    }
}
