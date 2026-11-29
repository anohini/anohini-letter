import os

/// The calibration line (`calibrationText`) is logged this often (by the sample clock).
public let lightLogIntervalMillis: Int64 = 30_000

/// The debug reading is refreshed at most this often (and at once when the light changes).
public let lightReadingRefreshMillis: Int64 = 1_000

/// What the monitor publishes after a sample: whether the room is dark (nil until known)
/// and the reading for the debug line.
public struct RoomLightUpdate: Equatable, Sendable {
    public let isDark: Bool?
    public let reading: RoomLightReading
}

/// The room's light as the camera sees it (port of Android's `RoomLightMonitor`): runs
/// `nextRoomLight` on each sampled frame's mean luma with a monotonic `clock`. Only that
/// number comes in; no image is seen or kept. Thread-safe: `onLuma` comes from the
/// camera queue; `onUpdate` is called (on that queue) when the light changes or the
/// reading refreshes. No samples: `isDark` stays nil, no signal.
public final class RoomLightMonitor: Sendable {
    private struct Window: Sendable {
        var state = RoomLightState()
        var range: LumaRange?
        var lastLogAtMillis: Int64?
        var lastReadingAtMillis: Int64?
        var update = RoomLightUpdate(isDark: nil, reading: RoomLightReading())
    }

    private let config: RoomLightConfig
    private let clock: @Sendable () -> Int64
    private let log: @Sendable (String) -> Void
    private let onUpdate: @Sendable (RoomLightUpdate) -> Void
    private let window = OSAllocatedUnfairLock(initialState: Window())

    public init(
        config: RoomLightConfig = .standard,
        clock: @escaping @Sendable () -> Int64,
        log: @escaping @Sendable (String) -> Void = { _ in },
        onUpdate: @escaping @Sendable (RoomLightUpdate) -> Void = { _ in }
    ) {
        self.config = config
        self.clock = clock
        self.log = log
        self.onUpdate = onUpdate
    }

    /// True while the room is dark, false while it is bright; nil until known.
    public var isDark: Bool? {
        window.withLock { $0.update.isDark }
    }

    /// The latest mean luma and light, for the debug line; refreshed at most once a second.
    public var reading: RoomLightReading {
        window.withLock { $0.update.reading }
    }

    /// One sampled frame's mean luma (0..255).
    public func onLuma(_ meanLuma: Float) {
        let now = clock()
        let (lines, published) = window.withLock { window in step(&window, meanLuma: meanLuma, now: now) }
        lines.forEach(log)
        if let published { onUpdate(published) }
    }

    /// Applies one sample; returns the log lines and the update to publish, if any.
    private func step(_ window: inout Window, meanLuma: Float, now: Int64) -> ([String], RoomLightUpdate?) {
        let previous = window.state.light
        window.state = nextRoomLight(window.state, meanLuma: meanLuma, nowMillis: now, config: config)
        let light = window.state.light
        let changed = light != previous
        var lines: [String] = []
        if changed { lines.append("now \(light?.label ?? "unknown") (mean luma \(oneDecimal(meanLuma)))") }
        let range = window.range?.including(meanLuma) ?? .of(meanLuma)
        let logNow = isDue(window.lastLogAtMillis, now: now, interval: lightLogIntervalMillis)
        if logNow {
            window.lastLogAtMillis = now
            lines.append(calibrationText(meanLuma: meanLuma, state: window.state, range: range, config: config))
        }
        window.range = logNow ? nil : range
        guard changed || isDue(window.lastReadingAtMillis, now: now, interval: lightReadingRefreshMillis) else { return (lines, nil) }
        window.lastReadingAtMillis = now
        let isDark = changed ? light.map { $0 == .dark } : window.update.isDark
        window.update = RoomLightUpdate(isDark: isDark, reading: RoomLightReading(meanLuma: Int(meanLuma.rounded()), light: light))
        return (lines, window.update)
    }

    private func isDue(_ lastAtMillis: Int64?, now: Int64, interval: Int64) -> Bool {
        guard let last = lastAtMillis else { return true }
        let elapsed = now - last
        return elapsed < 0 || elapsed >= interval
    }
}
