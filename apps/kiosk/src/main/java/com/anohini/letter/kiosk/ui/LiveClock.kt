package com.anohini.letter.kiosk.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.anohini.letter.kiosk.clock.DebugClock
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)

/**
 * What the room's felt clock shows ([FeltClockBlock]): real time, unless a debug build set
 * it to 7:05 ("Clock: 7:05", [DebugClock]). Nothing else on screen reads it.
 */
val LocalRoomClock = compositionLocalOf { DebugClock.REAL }

/**
 * Current local time as [clock] shows it (real time by default), refreshed at the top of
 * every minute. A set clock is off by whole minutes, so it turns with the real minute; a
 * new [clock] shows at once.
 */
@Composable
fun rememberCurrentMinute(clock: DebugClock = DebugClock.REAL): LocalDateTime {
    val now by produceState(initialValue = clock.at(LocalDateTime.now()), clock) {
        while (true) {
            val current = LocalDateTime.now()
            value = clock.at(current)
            val nextMinute = current.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(ChronoUnit.MILLIS.between(current, nextMinute).coerceAtLeast(1L))
        }
    }
    return now
}
