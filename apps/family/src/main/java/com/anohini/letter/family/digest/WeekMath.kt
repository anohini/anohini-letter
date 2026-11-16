package com.anohini.letter.family.digest

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** One ISO week: the digest document ID and its start (Monday 00:00 local). */
data class DigestWeek(val id: String, val startMillis: Long)

/** ISO-8601 week ID such as "2026-W47" (week-based year, so 2027-01-01 is "2026-W53"). */
fun isoWeekId(date: LocalDate): String {
    val year = date.get(IsoFields.WEEK_BASED_YEAR)
    val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
    return String.format(Locale.US, "%04d-W%02d", year, week)
}

/** The ISO week containing [nowMillis] on the local calendar of [zone]. */
fun currentWeek(nowMillis: Long, zone: ZoneId): DigestWeek {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return DigestWeek(
        id = isoWeekId(today),
        startMillis = monday.atStartOfDay(zone).toInstant().toEpochMilli()
    )
}
