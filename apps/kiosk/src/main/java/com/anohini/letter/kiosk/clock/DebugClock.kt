package com.anohini.letter.kiosk.clock

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The time of day debug "Clock: 7:05" sets the room's clock to (owner, 2026-11-29: filming a morning). */
val DEBUG_CLOCK_MORNING: LocalTime = LocalTime.of(7, 5)

/** [DEBUG_CLOCK_MORNING] as the menu and the debug line name it: "7:05". */
val DEBUG_CLOCK_MORNING_LABEL: String = DEBUG_CLOCK_MORNING.format(DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH))

/** A stored offset of a day or more is damaged (a set clock is always less than a day off). */
private const val MINUTES_PER_DAY = 24 * 60L

/**
 * Debug builds: what the room's felt clock shows, and the morning time Ano reports with the
 * daily letter ([com.anohini.letter.kiosk.letter.DailyLetter.upAtMillis]). Real time
 * ([REAL], "Clock: now"), or real time shifted by whole minutes ([offsetMinutes], "Clock:
 * 7:05"), so the shifted clock ticks with the real minute. Only the time of day is shifted;
 * the date stays the real day. Never the time of a note, a notice, a send, the day boundary
 * or any schedule rule. Release builds always use [REAL].
 */
data class DebugClock(val offsetMinutes: Long? = null) {

    /** Shifted ("Clock: 7:05"), not real time. */
    val isSet: Boolean
        get() = offsetMinutes != null

    /** What the clock shows at the real time [real]: the real date, the time of day shifted (wrapping at midnight). */
    fun at(real: LocalDateTime): LocalDateTime =
        offsetMinutes?.let { real.toLocalDate().atTime(real.toLocalTime().plusMinutes(it)) } ?: real

    /** [at] for the instant [realMillis], read in [zone]. */
    fun atMillis(realMillis: Long, zone: ZoneId): Long {
        if (offsetMinutes == null) return realMillis
        val real = Instant.ofEpochMilli(realMillis).atZone(zone).toLocalDateTime()
        return at(real).atZone(zone).toInstant().toEpochMilli()
    }

    /** The other choice: real time again, or from real time [DEBUG_CLOCK_MORNING] at the real time [real]. */
    fun toggled(real: LocalDateTime): DebugClock = if (isSet) REAL else setTo(DEBUG_CLOCK_MORNING, real)

    /** For the debug line: "clock now", or "clock 7:05 (-438 min)". */
    fun debugText(): String {
        val offset = offsetMinutes ?: return "clock now"
        val sign = if (offset >= 0) "+" else ""
        return "clock $DEBUG_CLOCK_MORNING_LABEL ($sign$offset min)"
    }

    companion object {
        val REAL = DebugClock()

        /**
         * The clock that shows [time] at the real time [real] (to the minute; the seconds run
         * on), and then runs on with the real clock.
         */
        fun setTo(time: LocalTime, real: LocalDateTime): DebugClock {
            val from = real.toLocalTime().truncatedTo(ChronoUnit.MINUTES)
            return DebugClock(Duration.between(from, time.truncatedTo(ChronoUnit.MINUTES)).toMinutes())
        }
    }
}

/**
 * A stored offset read back: [DebugClock.REAL] unless [offsetMinutes] was stored and is less
 * than a day, so a missing or damaged entry shows the real time, never a guess.
 */
fun decodeDebugClock(offsetMinutes: Long?): DebugClock =
    offsetMinutes?.takeIf { it > -MINUTES_PER_DAY && it < MINUTES_PER_DAY }?.let { DebugClock(it) } ?: DebugClock.REAL

/** Remembers the debug clock's choice on the device across restarts (debug builds only). */
interface DebugClockStore {
    /** The choice from an earlier run; [DebugClock.REAL] if none. */
    fun load(): DebugClock

    /** [clock] is the choice just made. */
    fun save(clock: DebugClock)
}
