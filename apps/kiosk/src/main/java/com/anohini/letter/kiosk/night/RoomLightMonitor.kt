package com.anohini.letter.kiosk.night

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

private const val TAG = "RoomLight"

/** The calibration line ([calibrationText]) is logged this often (by the sample clock). */
const val LIGHT_LOG_INTERVAL_MILLIS = 30_000L

/** The debug [RoomLightMonitor.reading] is refreshed at most this often (and at once when the light changes). */
const val LIGHT_READING_REFRESH_MILLIS = 1_000L

/**
 * The room's light as the camera sees it: runs [nextRoomLight] on each sampled frame's
 * mean luma ([onLuma]) with [clock] (elapsed realtime). Only that number per frame comes
 * in; no image is seen or kept here. Thread-safe: [onLuma] may come from the camera's
 * analysis thread while the flows are read anywhere.
 *
 * No samples (no camera permission, a camera error): [isDark] stays null, no signal.
 */
class RoomLightMonitor(
    private val config: RoomLightConfig = RoomLightConfig(),
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val log: (String) -> Unit = { Log.d(TAG, it) }
) {
    private var state = RoomLightState()
    /** The raw luma range since the last calibration line; null right after it. */
    private var window: LumaRange? = null
    private var lastLogAtMillis: Long? = null
    private var lastReadingAtMillis: Long? = null

    private val _isDark = MutableStateFlow<Boolean?>(null)

    /** True while the room is dark, false while it is bright; null until known. */
    val isDark: StateFlow<Boolean?> = _isDark.asStateFlow()

    private val _reading = MutableStateFlow(RoomLightReading())

    /** The latest mean luma and light, for the debug line; refreshed at most once a second. */
    val reading: StateFlow<RoomLightReading> = _reading.asStateFlow()

    /** One sampled frame's mean luma (0..255). */
    @Synchronized
    fun onLuma(meanLuma: Float) {
        val now = clock()
        val previous = state.light
        state = nextRoomLight(state, meanLuma, now, config)
        val light = state.light
        val changed = light != previous
        if (changed) {
            _isDark.value = light == RoomLight.DARK
            log("now ${light?.label} (mean luma ${oneDecimal(meanLuma)})")
        }
        val range = window?.including(meanLuma) ?: LumaRange.of(meanLuma)
        val logNow = isDue(lastLogAtMillis, now, LIGHT_LOG_INTERVAL_MILLIS)
        if (logNow) {
            lastLogAtMillis = now
            log(calibrationText(meanLuma, state, range, config))
        }
        window = if (logNow) null else range
        if (changed || isDue(lastReadingAtMillis, now, LIGHT_READING_REFRESH_MILLIS)) {
            lastReadingAtMillis = now
            _reading.value = RoomLightReading(meanLuma = meanLuma.roundToInt(), light = light)
        }
    }

    private fun isDue(lastAtMillis: Long?, nowMillis: Long, intervalMillis: Long): Boolean =
        lastAtMillis == null || nowMillis - lastAtMillis !in 0 until intervalMillis
}
