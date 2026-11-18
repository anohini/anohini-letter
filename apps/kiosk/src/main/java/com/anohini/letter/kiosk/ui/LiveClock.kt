package com.anohini.letter.kiosk.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.anohini.letter.kiosk.night.NightConfig
import com.anohini.letter.kiosk.night.isNightAt
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)

/** Current local time, refreshed at the top of every minute. */
@Composable
fun rememberCurrentMinute(): LocalDateTime {
    val now by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            val current = LocalDateTime.now()
            value = current
            val nextMinute = current.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(ChronoUnit.MILLIS.between(current, nextMinute).coerceAtLeast(1L))
        }
    }
    return now
}

/** Whether the kiosk shows its night theme now; follows the minute clock. */
@Composable
fun rememberIsNight(config: NightConfig = NightConfig()): Boolean =
    isNightAt(rememberCurrentMinute().toLocalTime(), config)
