package com.anohini.letter.kiosk.night

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalTime

/**
 * When the kiosk switches to its night theme (Deep Indigo ground, ivory text, dimmed
 * photos). Local wall-clock times; the window may cross midnight.
 * See docs/decisions.md, "Kiosk night theme 19:00-06:00 on Deep Indigo".
 */
data class NightConfig(
    /** Night begins at this time (inclusive). */
    val start: LocalTime = LocalTime.of(19, 0),
    /** Night ends at this time (exclusive). Equal to [start] turns the night theme off. */
    val end: LocalTime = LocalTime.of(6, 0)
)

/** True when [time] falls inside the night window of [config]. */
fun isNightAt(time: LocalTime, config: NightConfig = NightConfig()): Boolean {
    val start = config.start
    val end = config.end
    return when {
        start == end -> false
        start < end -> time >= start && time < end
        // The window crosses midnight: late evening or early morning.
        else -> time >= start || time < end
    }
}

/** The night window is checked this often, so night and morning start within half a minute. */
const val NIGHT_WINDOW_POLL_MILLIS = 30_000L

/**
 * Whether it is night by the clock ([isNightAt] on [now]), checked every
 * [NIGHT_WINDOW_POLL_MILLIS]; emits only changes. Runs until cancelled.
 */
fun nightWindowFlow(config: NightConfig = NightConfig(), now: () -> LocalTime = LocalTime::now): Flow<Boolean> = flow {
    while (true) {
        emit(isNightAt(now(), config))
        delay(NIGHT_WINDOW_POLL_MILLIS)
    }
}.distinctUntilChanged()
