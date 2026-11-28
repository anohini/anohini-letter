package com.anohini.letter.kiosk.night

import kotlin.math.exp

/*
 * Night in the kiosk follows the room's light, not the clock (docs/decisions.md, "Night
 * follows the room's light, not the clock"). The thresholds were calibrated on the Pixel on
 * 2026-11-28 (smoothed mean luma: lit room 118-160, lights off 11-44). For calibration, the
 * debug line shows the camera's mean luma ("light 137 (bright)"), and every 30 s the log (tag
 * RoomLight) gives the smoothed luma, the raw min and max and a pending switch.
 */

/** The room counts as dark while the smoothed mean luma (0..255) is below this. */
const val DARK_LUMA = 60f

/** The room counts as bright while the smoothed mean luma (0..255) is above this. */
const val BRIGHT_LUMA = 90f

/** A bright room turns dark after this much observed time below [DARK_LUMA] (the lights are off; owner, 2026-11-28). */
const val DARK_HOLD_MILLIS = 20_000L

/** A dark room turns bright after this much observed time above [BRIGHT_LUMA] (morning light or the lights on; owner, 2026-11-28). */
const val BRIGHT_HOLD_MILLIS = 20_000L

/** The first decision after start comes after this much observed time (auto exposure settles first). */
const val LIGHT_WARMUP_MILLIS = 10_000L

/**
 * Time constant of the exponential moving average the luma is smoothed with before the
 * thresholds: a dip of a second (auto exposure hunting, a hand) does not break a hold; a
 * person standing in front of the camera for several seconds does.
 */
const val LIGHT_SMOOTHING_MILLIS = 2_000L

/**
 * One sample counts for at most this much observed time (frames come every 250 ms): a pause
 * in the samples (a caption running, the app in the background) does not count, and does
 * not reset a pending switch or the warm-up.
 */
const val MAX_LIGHT_SAMPLE_STEP_MILLIS = 1_000L

enum class RoomLight(val label: String) { DARK("dark"), BRIGHT("bright") }

/** Thresholds and times of [nextRoomLight]; the defaults are the constants above. */
data class RoomLightConfig(
    val darkLuma: Float = DARK_LUMA,
    val brightLuma: Float = BRIGHT_LUMA,
    val darkHoldMillis: Long = DARK_HOLD_MILLIS,
    val brightHoldMillis: Long = BRIGHT_HOLD_MILLIS,
    val warmupMillis: Long = LIGHT_WARMUP_MILLIS,
    /** 0: no smoothing (each sample is taken as it is). */
    val smoothingMillis: Long = LIGHT_SMOOTHING_MILLIS,
    val maxSampleStepMillis: Long = MAX_LIGHT_SAMPLE_STEP_MILLIS
) {
    init {
        require(darkLuma <= brightLuma) { "The dark threshold must not be above the bright one." }
        require(darkHoldMillis >= 0 && brightHoldMillis >= 0 && warmupMillis >= 0) { "Hold times must not be negative." }
        require(smoothingMillis >= 0) { "The smoothing time must not be negative." }
        require(maxSampleStepMillis > 0) { "The sample step must be positive." }
    }
}

/** Immutable state of [nextRoomLight]. */
data class RoomLightState(
    /** The room's light; null until the warm-up has decided it. */
    val light: RoomLight? = null,
    /**
     * Observed time of the current run: the warm-up while [light] is null, otherwise a pending
     * switch to the other light. Null: nothing pending (or no sample yet).
     */
    val pendingMillis: Long? = null,
    /** The smoothed mean luma the thresholds are applied to; null before the first sample. */
    val smoothedLuma: Float? = null,
    /** When the last sample came; null before the first. */
    val lastSampleAtMillis: Long? = null
)

/** A switch on its way: to [light], after [remainingMillis] more of observed time. */
data class PendingRoomLight(val light: RoomLight, val remainingMillis: Long)

/**
 * The room's light after one more sample ([meanLuma], 0..255, at [nowMillis]). Pure.
 *
 * - The luma is smoothed first ([smoothLuma], time constant [RoomLightConfig.smoothingMillis],
 *   over the real time since the last sample); every threshold below applies to the smoothed value.
 * - Time is observed time: each sample adds the time since the last one, but at most
 *   [RoomLightConfig.maxSampleStepMillis]. A pause in the samples pauses the warm-up or a
 *   pending switch; it never resets them.
 * - Warm-up: after [RoomLightConfig.warmupMillis] of observed time, DARK if the smoothed luma
 *   is below the dark threshold, otherwise BRIGHT.
 * - Then, with hysteresis: a BRIGHT room turns DARK once the smoothed luma has stayed below
 *   [RoomLightConfig.darkLuma] for [RoomLightConfig.darkHoldMillis]; a DARK room turns BRIGHT
 *   once it has stayed above [RoomLightConfig.brightLuma] for [RoomLightConfig.brightHoldMillis].
 *   A smoothed value that is no longer past the target's threshold cancels the pending switch.
 */
fun nextRoomLight(
    state: RoomLightState,
    meanLuma: Float,
    nowMillis: Long,
    config: RoomLightConfig = RoomLightConfig()
): RoomLightState {
    val elapsed = state.lastSampleAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L
    val smoothed = smoothLuma(state.smoothedLuma, meanLuma, elapsed, config.smoothingMillis)
    val step = elapsed.coerceAtMost(config.maxSampleStepMillis)
    val sampled = state.copy(smoothedLuma = smoothed, lastSampleAtMillis = nowMillis)
    val light = state.light
    return if (light == null) warmUp(sampled, smoothed, step, config) else hold(sampled, light, smoothed, step, config)
}

/**
 * One step of the exponential moving average: [previous] moves toward [meanLuma] by
 * alpha = 1 - exp(-elapsed / smoothing), so after a long pause it simply jumps to the new
 * sample. Without a [previous] value, or without smoothing ([smoothingMillis] 0), the sample
 * is taken as it is.
 */
internal fun smoothLuma(previous: Float?, meanLuma: Float, elapsedMillis: Long, smoothingMillis: Long): Float {
    if (previous == null || smoothingMillis <= 0L) return meanLuma
    val alpha = 1.0 - exp(-elapsedMillis.coerceAtLeast(0L).toDouble() / smoothingMillis)
    return (previous + alpha * (meanLuma - previous)).toFloat()
}

/** The switch [state] is on its way to, if any; none during the warm-up. */
fun pendingRoomLight(state: RoomLightState, config: RoomLightConfig = RoomLightConfig()): PendingRoomLight? {
    val light = state.light ?: return null
    val pending = state.pendingMillis ?: return null
    val toward = light.other()
    return PendingRoomLight(toward, (config.holdFor(toward) - pending).coerceAtLeast(0L))
}

private fun warmUp(state: RoomLightState, smoothed: Float, step: Long, config: RoomLightConfig): RoomLightState {
    val observed = state.pendingMillis?.plus(step) ?: 0L
    if (observed < config.warmupMillis) return state.copy(pendingMillis = observed)
    val light = if (smoothed < config.darkLuma) RoomLight.DARK else RoomLight.BRIGHT
    return state.copy(light = light, pendingMillis = null)
}

private fun hold(state: RoomLightState, light: RoomLight, smoothed: Float, step: Long, config: RoomLightConfig): RoomLightState {
    val toward = light.other()
    if (!toward.isPast(smoothed, config)) return state.copy(pendingMillis = null)
    val pending = state.pendingMillis?.plus(step) ?: 0L
    if (pending < config.holdFor(toward)) return state.copy(pendingMillis = pending)
    return state.copy(light = toward, pendingMillis = null)
}

private fun RoomLight.other(): RoomLight = when (this) {
    RoomLight.DARK -> RoomLight.BRIGHT
    RoomLight.BRIGHT -> RoomLight.DARK
}

/** Whether [luma] is past this light's threshold: below the dark one, or above the bright one. */
private fun RoomLight.isPast(luma: Float, config: RoomLightConfig): Boolean = when (this) {
    RoomLight.DARK -> luma < config.darkLuma
    RoomLight.BRIGHT -> luma > config.brightLuma
}

private fun RoomLightConfig.holdFor(light: RoomLight): Long = when (light) {
    RoomLight.DARK -> darkHoldMillis
    RoomLight.BRIGHT -> brightHoldMillis
}
