package com.anohini.letter.kiosk.night

/*
 * Night in the kiosk follows the room's light, not the clock (docs/decisions.md, "Night
 * follows the room's light, not the clock"). The values below are starting points, to be
 * calibrated on the device: the debug line shows the camera's mean luma ("light 37 (bright)").
 */

/** The room counts as dark while the camera's mean luma (0..255) stays below this. */
const val DARK_LUMA = 20f

/** The room counts as bright while the camera's mean luma (0..255) stays above this. */
const val BRIGHT_LUMA = 40f

/** A bright room turns dark after this long below [DARK_LUMA] (the lights are off, not a shadow). */
const val DARK_HOLD_MILLIS = 60_000L

/** A dark room turns bright after this long above [BRIGHT_LUMA] (morning light or the lights on, not a phone screen). */
const val BRIGHT_HOLD_MILLIS = 120_000L

/** The first decision after start comes after this long of samples (auto exposure settles first). */
const val LIGHT_WARMUP_MILLIS = 10_000L

/** Samples further apart than this (the camera paused) restart a pending switch or the warm-up. */
const val MAX_LIGHT_SAMPLE_GAP_MILLIS = 5_000L

enum class RoomLight(val label: String) { DARK("dark"), BRIGHT("bright") }

/** Thresholds and hold times of [nextRoomLight]; the defaults are the constants above. */
data class RoomLightConfig(
    val darkLuma: Float = DARK_LUMA,
    val brightLuma: Float = BRIGHT_LUMA,
    val darkHoldMillis: Long = DARK_HOLD_MILLIS,
    val brightHoldMillis: Long = BRIGHT_HOLD_MILLIS,
    val warmupMillis: Long = LIGHT_WARMUP_MILLIS,
    val maxSampleGapMillis: Long = MAX_LIGHT_SAMPLE_GAP_MILLIS
) {
    init {
        require(darkLuma <= brightLuma) { "The dark threshold must not be above the bright one." }
        require(darkHoldMillis >= 0 && brightHoldMillis >= 0 && warmupMillis >= 0) { "Hold times must not be negative." }
        require(maxSampleGapMillis > 0) { "The sample gap must be positive." }
    }
}

/** Immutable state of [nextRoomLight]. */
data class RoomLightState(
    /** The room's light; null until the warm-up has decided it. */
    val light: RoomLight? = null,
    /** When the current run began: the warm-up (while [light] is null) or a pending switch. Null: nothing pending. */
    val pendingSinceMillis: Long? = null,
    /** During the warm-up: every sample so far was below the dark threshold. */
    val warmupAllDark: Boolean = true,
    /** When the last sample came; null before the first. */
    val lastSampleAtMillis: Long? = null
)

/**
 * The room's light after one more sample ([meanLuma], 0..255, at [nowMillis]). Pure.
 *
 * - Warm-up: the first decision comes once samples have run for [RoomLightConfig.warmupMillis]:
 *   DARK if every one of them was below the dark threshold, otherwise BRIGHT.
 * - Then, with hysteresis: a BRIGHT room turns DARK once the luma stays below
 *   [RoomLightConfig.darkLuma] for [RoomLightConfig.darkHoldMillis]; a DARK room turns BRIGHT
 *   once it stays above [RoomLightConfig.brightLuma] for [RoomLightConfig.brightHoldMillis].
 *   A sample in between, or on the current side, keeps the state and drops the pending switch.
 * - A gap of more than [RoomLightConfig.maxSampleGapMillis] between samples is not time in
 *   the pending state: the hold (or the warm-up) starts again from the new sample.
 */
fun nextRoomLight(
    state: RoomLightState,
    meanLuma: Float,
    nowMillis: Long,
    config: RoomLightConfig = RoomLightConfig()
): RoomLightState {
    val resumed = if (isGap(state.lastSampleAtMillis, nowMillis, config)) state.withNothingPending() else state
    val light = resumed.light
    val next = if (light == null) warmUp(resumed, meanLuma, nowMillis, config) else hold(resumed, light, meanLuma, nowMillis, config)
    return next.copy(lastSampleAtMillis = nowMillis)
}

private fun isGap(lastSampleAtMillis: Long?, nowMillis: Long, config: RoomLightConfig): Boolean =
    lastSampleAtMillis != null && nowMillis - lastSampleAtMillis !in 0..config.maxSampleGapMillis

private fun RoomLightState.withNothingPending(): RoomLightState = copy(pendingSinceMillis = null, warmupAllDark = true)

private fun warmUp(state: RoomLightState, meanLuma: Float, nowMillis: Long, config: RoomLightConfig): RoomLightState {
    val since = state.pendingSinceMillis ?: nowMillis
    val allDark = state.warmupAllDark && meanLuma < config.darkLuma
    if (nowMillis - since < config.warmupMillis) return state.copy(pendingSinceMillis = since, warmupAllDark = allDark)
    return state.copy(light = if (allDark) RoomLight.DARK else RoomLight.BRIGHT).withNothingPending()
}

private fun hold(state: RoomLightState, light: RoomLight, meanLuma: Float, nowMillis: Long, config: RoomLightConfig): RoomLightState {
    val toward = switchToward(light, meanLuma, config) ?: return state.copy(pendingSinceMillis = null)
    val since = state.pendingSinceMillis ?: nowMillis
    if (nowMillis - since < config.holdFor(toward)) return state.copy(pendingSinceMillis = since)
    return state.copy(light = toward, pendingSinceMillis = null)
}

/** The other light, if [meanLuma] is past its threshold; null in between or on [light]'s own side. */
private fun switchToward(light: RoomLight, meanLuma: Float, config: RoomLightConfig): RoomLight? = when (light) {
    RoomLight.BRIGHT -> RoomLight.DARK.takeIf { meanLuma < config.darkLuma }
    RoomLight.DARK -> RoomLight.BRIGHT.takeIf { meanLuma > config.brightLuma }
}

private fun RoomLightConfig.holdFor(light: RoomLight): Long = when (light) {
    RoomLight.DARK -> darkHoldMillis
    RoomLight.BRIGHT -> brightHoldMillis
}
