package com.anohini.letter.kiosk.letter

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The clock half of the daily letter: which day a moment belongs to, when the latest write
 * is due, and when a waiting letter goes out without a morning. Plain rules, no AI. The
 * room's light (the night and the morning) is followed by [DailyLetters].
 */
class LetterSchedule(
    val config: LetterConfig = LetterConfig(),
    private val zone: () -> ZoneId = ZoneId::systemDefault
) {
    /** The day [millis] belongs to: its local date, or the day before until [LetterConfig.dayStart]. */
    fun dayOf(millis: Long): LocalDate {
        val local = Instant.ofEpochMilli(millis).atZone(zone()).toLocalDateTime()
        val date = local.toLocalDate()
        return if (local.toLocalTime() < config.dayStart) date.minusDays(1) else date
    }

    /**
     * The day a night that settled at [settledAtMillis] writes the letter for (the day the
     * settling belongs to, so a write retried after 04:00 is still for that day); null when
     * that day has its letter already, or the night settled before [LetterConfig.nightWriteFrom].
     */
    fun nightWriteDay(settledAtMillis: Long, writtenDay: LocalDate?): LocalDate? {
        val day = dayOf(settledAtMillis)
        if (day == writtenDay) return null
        val from = config.nightWriteFrom ?: return day
        return day.takeIf { settledAtMillis >= dayMillisAt(day, from) }
    }

    /** True when a morning (the room light again) at [morningAtMillis] sends the letter of [letterDay]. */
    fun morningSends(morningAtMillis: Long, letterDay: LocalDate): Boolean =
        !config.morningSendsNextDayOnly || dayOf(morningAtMillis).isAfter(letterDay)

    /**
     * The day whose letter is due at the latest time: from [LetterConfig.latestWrite] until
     * the day ends, if that day has no letter yet. Null otherwise.
     */
    fun latestWriteDue(nowMillis: Long, writtenDay: LocalDate?): LocalDate? {
        val day = dayOf(nowMillis)
        if (day == writtenDay) return null
        return day.takeIf { nowMillis >= latestWriteMillis(it) }
    }

    /** True once the letter of [letterDay] is past its send deadline (the next day's [LetterConfig.sendDeadline]). */
    fun deadlinePassed(nowMillis: Long, letterDay: LocalDate): Boolean =
        nowMillis >= millisAt(letterDay.plusDays(1), config.sendDeadline)

    private fun latestWriteMillis(day: LocalDate): Long = dayMillisAt(day, config.latestWrite)

    /** [time] within [day]: a time before the day's start (after midnight) falls on the next date. */
    private fun dayMillisAt(day: LocalDate, time: LocalTime): Long {
        val date = if (time < config.dayStart) day.plusDays(1) else day
        return millisAt(date, time)
    }

    private fun millisAt(date: LocalDate, time: LocalTime): Long =
        date.atTime(time).atZone(zone()).toInstant().toEpochMilli()
}
