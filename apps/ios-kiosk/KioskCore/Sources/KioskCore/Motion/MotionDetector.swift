/// Tuning for non-AI motion detection (Android's `MotionConfig`). Defaults are a starting
/// point for a living room.
public struct MotionConfig: Equatable, Sendable {
    /// A pixel counts as changed when its luma differs by more than this (0-255).
    public let pixelDiffThreshold: Int
    /// Minimum mean absolute luma difference over the whole frame.
    public let minMeanDiff: Double
    /// Minimum fraction of changed pixels (0.0-1.0). Filters out noise and tiny specks.
    public let minChangedFraction: Double
    /// After an event, further motion is ignored for this long so one movement is one event.
    public let cooldownMillis: Int64

    public init(pixelDiffThreshold: Int = 25, minMeanDiff: Double = 2.0, minChangedFraction: Double = 0.02, cooldownMillis: Int64 = 3_000) {
        self.pixelDiffThreshold = pixelDiffThreshold
        self.minMeanDiff = minMeanDiff
        self.minChangedFraction = minChangedFraction
        self.cooldownMillis = cooldownMillis
    }
}

/// Immutable detector state: the reference frame and when the last event fired.
public struct MotionState: Equatable, Sendable {
    public let previous: LumaFrame?
    public let lastMotionAtMillis: Int64?

    public init(previous: LumaFrame? = nil, lastMotionAtMillis: Int64? = nil) {
        self.previous = previous
        self.lastMotionAtMillis = lastMotionAtMillis
    }

    /// The same state without a reference frame (the next frame starts afresh).
    public func withoutReference() -> MotionState {
        MotionState(previous: nil, lastMotionAtMillis: lastMotionAtMillis)
    }
}

public struct MotionDecision: Equatable, Sendable {
    public let state: MotionState
    public let motion: Bool
}

/// Frame differencing between consecutive luma frames. Pure: returns a new state each time.
public struct MotionDetector: Sendable {
    private let config: MotionConfig

    public init(config: MotionConfig = MotionConfig()) {
        self.config = config
    }

    public func evaluate(state: MotionState, frame: LumaFrame, nowMillis: Int64) -> MotionDecision {
        guard let previous = state.previous, previous.sameSize(as: frame) else {
            return MotionDecision(state: MotionState(previous: frame, lastMotionAtMillis: nil), motion: false)
        }
        let lastMotion = state.lastMotionAtMillis
        let coolingDown = lastMotion.map { nowMillis - $0 < config.cooldownMillis } ?? false
        let motion = isChanged(previous: previous, current: frame) && !coolingDown
        return MotionDecision(
            state: MotionState(previous: frame, lastMotionAtMillis: motion ? nowMillis : lastMotion),
            motion: motion
        )
    }

    private func isChanged(previous: LumaFrame, current: LumaFrame) -> Bool {
        var diffSum = 0
        var changedCount = 0
        for (old, new) in zip(previous.pixels, current.pixels) {
            let diff = abs(Int(new) - Int(old))
            diffSum += diff
            if diff > config.pixelDiffThreshold { changedCount += 1 }
        }
        let count = Double(current.pixels.count)
        return Double(diffSum) / count >= config.minMeanDiff && Double(changedCount) / count >= config.minChangedFraction
    }
}
