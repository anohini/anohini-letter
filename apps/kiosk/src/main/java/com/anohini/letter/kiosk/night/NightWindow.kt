package com.anohini.letter.kiosk.night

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
