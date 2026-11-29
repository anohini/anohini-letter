package com.anohini.letter.family.home

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Times and dates as the family app writes them. UI strings are English only, so the
 * formatters are pinned to Locale.US and 24-hour times. iOS: `Labels.swift`.
 */

private val CLOCK_FORMAT = DateTimeFormatter.ofPattern("H:mm", Locale.US)
private val HEADER_DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)

/** "9:12": 24-hour, without a leading zero (a moment on a detail, a notice). */
fun clockLabel(millis: Long, zone: ZoneId): String = CLOCK_FORMAT.format(Instant.ofEpochMilli(millis).atZone(zone))

/** "Sun, Nov 29": today, at the top of Home. */
fun headerDateLabel(day: LocalDate): String = HEADER_DATE_FORMAT.format(day)

internal fun localDate(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
