package com.anohini.letter.kiosk.night

import java.util.Locale

/** The raw mean luma range of the samples in one log window. Immutable. */
data class LumaRange(val min: Float, val max: Float) {

    /** This range widened to take in [luma]. */
    fun including(luma: Float): LumaRange = LumaRange(min = minOf(min, luma), max = maxOf(max, luma))

    companion object {
        fun of(luma: Float): LumaRange = LumaRange(min = luma, max = luma)
    }
}

/**
 * The calibration log line, e.g. "mean luma 132.4 (smoothed 130.1, min 12.0, max 140.3), dark,
 * bright in 8 s": the latest raw sample, the smoothed luma, the raw [range] of the window, the
 * room's light ("unknown" during the warm-up) and a pending switch with its remaining observed
 * time, rounded up to whole seconds.
 */
fun calibrationText(
    meanLuma: Float,
    state: RoomLightState,
    range: LumaRange,
    config: RoomLightConfig = RoomLightConfig()
): String {
    val smoothed = state.smoothedLuma ?: meanLuma
    val lumas = "mean luma ${oneDecimal(meanLuma)} (smoothed ${oneDecimal(smoothed)}, " +
        "min ${oneDecimal(range.min)}, max ${oneDecimal(range.max)})"
    val pending = pendingRoomLight(state, config)?.let { ", ${it.light.label} in ${wholeSecondsUp(it.remainingMillis)} s" }.orEmpty()
    return "$lumas, ${state.light?.label ?: "unknown"}$pending"
}

internal fun oneDecimal(value: Float): String = String.format(Locale.ROOT, "%.1f", value)

private fun wholeSecondsUp(millis: Long): Long = (millis + 999L) / 1_000L
