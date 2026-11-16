package com.anohini.letter.family.timeline

import com.anohini.letter.core.CaptionEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One day of the timeline: a header and its captions, newest first. */
data class DaySection(
    val label: String,
    val entries: List<CaptionEntry>
)

// UI strings are English only, so the formatters are pinned to Locale.US.
private val SAME_YEAR_FORMAT = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)
private val OTHER_YEAR_FORMAT = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

/** Groups captions by local day in [zone]; sections and entries are newest first. */
fun groupByDay(entries: List<CaptionEntry>, nowMillis: Long, zone: ZoneId): List<DaySection> {
    val today = localDate(nowMillis, zone)
    return entries
        .sortedByDescending { it.capturedAtMillis }
        .groupBy { localDate(it.capturedAtMillis, zone) }
        .map { (day, dayEntries) -> DaySection(dayLabel(day, today), dayEntries) }
}

/** "Today", "Yesterday", else e.g. "Saturday, November 14" (with the year if not this year). */
fun dayLabel(day: LocalDate, today: LocalDate): String = when {
    day == today -> "Today"
    day == today.minusDays(1) -> "Yesterday"
    day.year == today.year -> SAME_YEAR_FORMAT.format(day)
    else -> OTHER_YEAR_FORMAT.format(day)
}

/** 24-hour "HH:mm" in [zone]. */
fun timeLabel(millis: Long, zone: ZoneId): String =
    TIME_FORMAT.format(Instant.ofEpochMilli(millis).atZone(zone))

private fun localDate(millis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
