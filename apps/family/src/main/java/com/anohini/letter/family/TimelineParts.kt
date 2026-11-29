package com.anohini.letter.family

import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.DigestOutcome
import com.anohini.letter.family.digest.digestErrorMessage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val NOT_ENOUGH_NOTES_TEXT = "Not enough notes yet this week."

private const val DAYS_AFTER_MONDAY = 6L

// UI strings are English only, so the formatter is pinned to Locale.US.
private val WEEK_DAY_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.US)

/** The weekly digest card, in the "All notes" fold. */
sealed interface DigestCardState {
    data object Loading : DigestCardState
    data class Ready(val digest: WeeklyDigest) : DigestCardState
    /** No digest yet: offer to write one. [message] explains a previous attempt. */
    data class CanWrite(val message: String? = null) : DigestCardState
    data object Writing : DigestCardState
    /** Could not even read whether a digest exists; offer a retry. */
    data class LoadFailed(val message: String) : DigestCardState
}

/** Progress and the last result of sending photos to the home frame. */
data class PhotoSendState(
    val isSending: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val message: String? = null
)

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

/** The digest's week, Monday to Sunday, in the card's corner: "Nov 16\u201322", "Nov 30 \u2013 Dec 6". */
fun digestWeekLabel(weekStartMillis: Long, zone: ZoneId): String {
    val monday = Instant.ofEpochMilli(weekStartMillis).atZone(zone).toLocalDate()
    val sunday = monday.plusDays(DAYS_AFTER_MONDAY)
    val start = WEEK_DAY_FORMAT.format(monday)
    return if (sunday.month == monday.month) "$start\u2013${sunday.dayOfMonth}" else "$start \u2013 ${WEEK_DAY_FORMAT.format(sunday)}"
}

/** "Sending photo 2 of 3..." while sending. */
fun photoProgressText(state: PhotoSendState): String =
    "Sending photo ${(state.done + 1).coerceAtMost(state.total)} of ${state.total}..."

fun PhotoSendState.started(total: Int): PhotoSendState = PhotoSendState(isSending = true, total = total)

fun PhotoSendState.progressed(done: Int, total: Int): PhotoSendState = copy(done = done, total = total)

fun PhotoSendState.finished(message: String): PhotoSendState = PhotoSendState(message = message)
