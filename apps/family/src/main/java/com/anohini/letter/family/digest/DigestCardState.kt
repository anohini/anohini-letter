package com.anohini.letter.family.digest

import com.anohini.letter.core.WeeklyDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The weekly digest card at the foot of a home's detail: its states, calm copy, and the
 * week at its top. iOS: `DigestCardState.swift`.
 */

const val NOT_ENOUGH_NOTES_TEXT = "Not enough notes yet this week."
const val WRITE_DIGEST_LABEL = "Sum up this week"

private const val DAYS_AFTER_MONDAY = 6L

// UI strings are English only, so the formatter is pinned to Locale.US.
private val WEEK_DAY_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.US)

sealed interface DigestCardState {
    data object Loading : DigestCardState
    data class Ready(val digest: WeeklyDigest) : DigestCardState
    /** No digest yet: offer to write one. [message] explains a previous attempt. */
    data class CanWrite(val message: String? = null) : DigestCardState
    data object Writing : DigestCardState
    /** Could not even read whether a digest exists; offer a retry. */
    data class LoadFailed(val message: String) : DigestCardState
}

fun DigestOutcome.toLoadedCard(): DigestCardState = when (this) {
    is DigestOutcome.Ready -> DigestCardState.Ready(digest)
    DigestOutcome.Missing -> DigestCardState.CanWrite()
    DigestOutcome.NotEnoughNotes -> DigestCardState.CanWrite(NOT_ENOUGH_NOTES_TEXT)
    is DigestOutcome.Failed -> DigestCardState.LoadFailed(digestErrorMessage(kind))
}

fun DigestOutcome.toWrittenCard(): DigestCardState = when (this) {
    is DigestOutcome.Ready -> DigestCardState.Ready(digest)
    DigestOutcome.Missing -> DigestCardState.CanWrite()
    DigestOutcome.NotEnoughNotes -> DigestCardState.CanWrite(NOT_ENOUGH_NOTES_TEXT)
    is DigestOutcome.Failed -> DigestCardState.CanWrite(digestErrorMessage(kind))
}

/** The digest's week, Monday to Sunday, at the card's top: "Nov 23 – 29", "Nov 30 – Dec 6". */
fun digestWeekLabel(weekStartMillis: Long, zone: ZoneId): String {
    val monday = Instant.ofEpochMilli(weekStartMillis).atZone(zone).toLocalDate()
    val sunday = monday.plusDays(DAYS_AFTER_MONDAY)
    val start = WEEK_DAY_FORMAT.format(monday)
    val end = if (sunday.month == monday.month) "${sunday.dayOfMonth}" else WEEK_DAY_FORMAT.format(sunday)
    return "$start – $end"
}
