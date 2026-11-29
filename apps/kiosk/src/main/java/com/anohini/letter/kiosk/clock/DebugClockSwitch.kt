package com.anohini.letter.kiosk.clock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Debug builds: the menu's "Clock: now" / "Clock: 7:05" switch ([DebugClock]), remembered
 * across restarts ([store]; null: not remembered). The room's clock follows [clock]; the
 * daily letter takes its morning time from [upAtMillis]. Safe to read from any thread.
 */
class DebugClockSwitch(
    private val store: DebugClockStore? = null,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault
) {
    private val _clock = MutableStateFlow(store?.load() ?: DebugClock.REAL)

    val clock: StateFlow<DebugClock> = _clock.asStateFlow()

    /** Real time becomes 7:05 now; 7:05 becomes real time at once. Remembered for the next start. */
    fun toggle() {
        val next = _clock.updateAndGet { it.toggled(now()) }
        store?.save(next)
    }

    /** The morning time Ano reports with the letter for a morning seen at the real time [realMillis]. */
    fun upAtMillis(realMillis: Long): Long = _clock.value.atMillis(realMillis, zone())
}
