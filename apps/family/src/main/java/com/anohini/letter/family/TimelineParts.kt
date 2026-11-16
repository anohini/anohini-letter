package com.anohini.letter.family

import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.DigestOutcome
import com.anohini.letter.family.digest.digestErrorMessage

const val NOT_ENOUGH_NOTES_TEXT = "Not enough notes yet this week."

/** The "This week" card. */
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

/** "Written in the cloud from 12 notes" (singular for one). */
fun digestSourceLine(captionCount: Int): String =
    "Written in the cloud from $captionCount ${if (captionCount == 1) "note" else "notes"}"

/** "Sending photo 2 of 3..." while sending. */
fun photoProgressText(state: PhotoSendState): String =
    "Sending photo ${(state.done + 1).coerceAtMost(state.total)} of ${state.total}..."

fun PhotoSendState.started(total: Int): PhotoSendState = PhotoSendState(isSending = true, total = total)

fun PhotoSendState.progressed(done: Int, total: Int): PhotoSendState = copy(done = done, total = total)

fun PhotoSendState.finished(message: String): PhotoSendState = PhotoSendState(message = message)
