import Foundation

/// The raw mean luma range of the samples in one log window. Immutable.
public struct LumaRange: Equatable, Sendable {
    public let min: Float
    public let max: Float

    public init(min: Float, max: Float) {
        self.min = min
        self.max = max
    }

    public static func of(_ luma: Float) -> LumaRange {
        LumaRange(min: luma, max: luma)
    }

    /// This range widened to take in `luma`.
    public func including(_ luma: Float) -> LumaRange {
        LumaRange(min: Swift.min(min, luma), max: Swift.max(max, luma))
    }
}

/// The calibration log line, e.g. "mean luma 132.4 (smoothed 130.1, min 12.0, max 140.3),
/// dark, bright in 8 s" (same text as Android's `calibrationText`).
public func calibrationText(meanLuma: Float, state: RoomLightState, range: LumaRange, config: RoomLightConfig = .standard) -> String {
    let smoothed = state.smoothedLuma ?? meanLuma
    let lumas = "mean luma \(oneDecimal(meanLuma)) (smoothed \(oneDecimal(smoothed)), min \(oneDecimal(range.min)), max \(oneDecimal(range.max)))"
    let pending = pendingRoomLight(state, config: config).map { ", \($0.light.label) in \(wholeSecondsUp($0.remainingMillis)) s" } ?? ""
    return "\(lumas), \(state.light?.label ?? "unknown")\(pending)"
}

func oneDecimal(_ value: Float) -> String {
    String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), Double(value))
}

private func wholeSecondsUp(_ millis: Int64) -> Int64 {
    (millis + 999) / 1_000
}
