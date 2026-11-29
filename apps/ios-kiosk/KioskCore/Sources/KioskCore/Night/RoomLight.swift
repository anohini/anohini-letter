import Foundation

/*
 * Night in the kiosk follows the room's light, not the clock (port of Android's
 * night/RoomLight.kt; docs/decisions.md). The thresholds were calibrated on the Pixel
 * (smoothed mean luma: lit room 118-160, lights off 11-44) and must be recalibrated on
 * the iPhone from the calibration log (category "roomlight").
 */

/// The room counts as dark while the smoothed mean luma (0..255) is below this.
public let darkLuma: Float = 60
/// The room counts as bright while the smoothed mean luma (0..255) is above this.
public let brightLuma: Float = 90
/// A bright room turns dark after this much observed time below `darkLuma`.
public let darkHoldMillis: Int64 = 20_000
/// A dark room turns bright after this much observed time above `brightLuma`.
public let brightHoldMillis: Int64 = 20_000
/// The first decision after start comes after this much observed time (auto exposure settles).
public let lightWarmupMillis: Int64 = 10_000
/// Time constant of the exponential moving average applied before the thresholds.
public let lightSmoothingMillis: Int64 = 2_000
/// One sample counts for at most this much observed time: a pause in the samples (a
/// caption running, the app in the background) neither counts nor resets anything.
public let maxLightSampleStepMillis: Int64 = 1_000

public enum RoomLight: String, Sendable {
    case dark
    case bright

    public var label: String { rawValue }

    var other: RoomLight { self == .dark ? .bright : .dark }
}

/// Thresholds and times of `nextRoomLight`; the defaults are the constants above.
public struct RoomLightConfig: Equatable, Sendable {
    public let darkLuma: Float
    public let brightLuma: Float
    public let darkHoldMillis: Int64
    public let brightHoldMillis: Int64
    public let warmupMillis: Int64
    /// 0: no smoothing (each sample is taken as it is).
    public let smoothingMillis: Int64
    public let maxSampleStepMillis: Int64

    /// Nil for an inconsistent configuration (dark above bright, negative times, zero step).
    public init?(
        darkLuma: Float = KioskCore.darkLuma,
        brightLuma: Float = KioskCore.brightLuma,
        darkHoldMillis: Int64 = KioskCore.darkHoldMillis,
        brightHoldMillis: Int64 = KioskCore.brightHoldMillis,
        warmupMillis: Int64 = lightWarmupMillis,
        smoothingMillis: Int64 = lightSmoothingMillis,
        maxSampleStepMillis: Int64 = maxLightSampleStepMillis
    ) {
        guard darkLuma <= brightLuma,
              darkHoldMillis >= 0, brightHoldMillis >= 0, warmupMillis >= 0,
              smoothingMillis >= 0, maxSampleStepMillis > 0
        else { return nil }
        self.init(
            checkedDarkLuma: darkLuma, brightLuma: brightLuma, darkHoldMillis: darkHoldMillis,
            brightHoldMillis: brightHoldMillis, warmupMillis: warmupMillis,
            smoothingMillis: smoothingMillis, maxSampleStepMillis: maxSampleStepMillis
        )
    }

    private init(
        checkedDarkLuma darkLuma: Float, brightLuma: Float, darkHoldMillis: Int64, brightHoldMillis: Int64,
        warmupMillis: Int64, smoothingMillis: Int64, maxSampleStepMillis: Int64
    ) {
        self.darkLuma = darkLuma
        self.brightLuma = brightLuma
        self.darkHoldMillis = darkHoldMillis
        self.brightHoldMillis = brightHoldMillis
        self.warmupMillis = warmupMillis
        self.smoothingMillis = smoothingMillis
        self.maxSampleStepMillis = maxSampleStepMillis
    }

    /// The calibrated defaults (the constants above).
    public static let standard = RoomLightConfig(
        checkedDarkLuma: KioskCore.darkLuma, brightLuma: KioskCore.brightLuma,
        darkHoldMillis: KioskCore.darkHoldMillis, brightHoldMillis: KioskCore.brightHoldMillis,
        warmupMillis: lightWarmupMillis, smoothingMillis: lightSmoothingMillis,
        maxSampleStepMillis: maxLightSampleStepMillis
    )

    func hold(for light: RoomLight) -> Int64 {
        light == .dark ? darkHoldMillis : brightHoldMillis
    }

    /// Whether `luma` is past `light`'s threshold: below the dark one, or above the bright one.
    func isPast(_ light: RoomLight, luma: Float) -> Bool {
        light == .dark ? luma < darkLuma : luma > brightLuma
    }
}

/// Immutable state of `nextRoomLight`.
public struct RoomLightState: Equatable, Sendable {
    /// The room's light; nil until the warm-up has decided it.
    public let light: RoomLight?
    /// Observed time of the current run: the warm-up while `light` is nil, otherwise a
    /// pending switch to the other light. Nil: nothing pending (or no sample yet).
    public let pendingMillis: Int64?
    /// The smoothed mean luma the thresholds are applied to; nil before the first sample.
    public let smoothedLuma: Float?
    /// When the last sample came; nil before the first.
    public let lastSampleAtMillis: Int64?

    public init(light: RoomLight? = nil, pendingMillis: Int64? = nil, smoothedLuma: Float? = nil, lastSampleAtMillis: Int64? = nil) {
        self.light = light
        self.pendingMillis = pendingMillis
        self.smoothedLuma = smoothedLuma
        self.lastSampleAtMillis = lastSampleAtMillis
    }

    func with(light: RoomLight?, pendingMillis: Int64?) -> RoomLightState {
        RoomLightState(light: light, pendingMillis: pendingMillis, smoothedLuma: smoothedLuma, lastSampleAtMillis: lastSampleAtMillis)
    }
}

/// A switch on its way: to `light`, after `remainingMillis` more of observed time.
public struct PendingRoomLight: Equatable, Sendable {
    public let light: RoomLight
    public let remainingMillis: Int64
}

/// The room's light after one more sample (`meanLuma`, 0..255, at `nowMillis`). Pure.
/// See Android's `nextRoomLight` for the full rules: smoothing, observed time, warm-up,
/// then hysteresis with holds; a smoothed value no longer past the target's threshold
/// cancels a pending switch.
public func nextRoomLight(
    _ state: RoomLightState,
    meanLuma: Float,
    nowMillis: Int64,
    config: RoomLightConfig = .standard
) -> RoomLightState {
    let elapsed = state.lastSampleAtMillis.map { max(0, nowMillis - $0) } ?? 0
    let smoothed = smoothLuma(previous: state.smoothedLuma, meanLuma: meanLuma, elapsedMillis: elapsed, smoothingMillis: config.smoothingMillis)
    let step = min(elapsed, config.maxSampleStepMillis)
    let sampled = RoomLightState(light: state.light, pendingMillis: state.pendingMillis, smoothedLuma: smoothed, lastSampleAtMillis: nowMillis)
    guard let light = state.light else { return warmUp(sampled, smoothed: smoothed, step: step, config: config) }
    return hold(sampled, light: light, smoothed: smoothed, step: step, config: config)
}

/// One step of the exponential moving average: `previous` moves toward `meanLuma` by
/// alpha = 1 - exp(-elapsed / smoothing). Without `previous`, or without smoothing, the
/// sample is taken as it is.
public func smoothLuma(previous: Float?, meanLuma: Float, elapsedMillis: Int64, smoothingMillis: Int64) -> Float {
    guard let previous, smoothingMillis > 0 else { return meanLuma }
    let alpha = 1.0 - exp(-Double(max(0, elapsedMillis)) / Double(smoothingMillis))
    return Float(Double(previous) + alpha * Double(meanLuma - previous))
}

/// The switch `state` is on its way to, if any; none during the warm-up.
public func pendingRoomLight(_ state: RoomLightState, config: RoomLightConfig = .standard) -> PendingRoomLight? {
    guard let light = state.light, let pending = state.pendingMillis else { return nil }
    let toward = light.other
    return PendingRoomLight(light: toward, remainingMillis: max(0, config.hold(for: toward) - pending))
}

private func warmUp(_ state: RoomLightState, smoothed: Float, step: Int64, config: RoomLightConfig) -> RoomLightState {
    let observed = state.pendingMillis.map { $0 + step } ?? 0
    guard observed >= config.warmupMillis else { return state.with(light: nil, pendingMillis: observed) }
    return state.with(light: smoothed < config.darkLuma ? .dark : .bright, pendingMillis: nil)
}

private func hold(_ state: RoomLightState, light: RoomLight, smoothed: Float, step: Int64, config: RoomLightConfig) -> RoomLightState {
    let toward = light.other
    guard config.isPast(toward, luma: smoothed) else { return state.with(light: light, pendingMillis: nil) }
    let pending = state.pendingMillis.map { $0 + step } ?? 0
    guard pending >= config.hold(for: toward) else { return state.with(light: light, pendingMillis: pending) }
    return state.with(light: toward, pendingMillis: nil)
}
