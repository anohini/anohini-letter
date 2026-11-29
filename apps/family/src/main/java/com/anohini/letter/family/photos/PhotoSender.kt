package com.anohini.letter.family.photos

import com.anohini.letter.family.household.Home
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A write still pending after this long is left to Firestore's offline queue
 * (it is sent when the connection is back) and reported as pending.
 */
const val PHOTO_UPLOAD_TIMEOUT_MILLIS = 45_000L

/** A photo removal still unconfirmed after this long is reported as pending. */
const val PHOTO_DELETE_TIMEOUT_MILLIS = 15_000L

/** Why a picked photo cannot be sent. */
enum class PhotoError { TOO_LARGE, UNREADABLE }

/** The picked photo, read and resized right after it is picked (held in memory only), or why it cannot be sent. */
sealed interface PhotoPreparation {
    data class Ready(val photo: EncodedPhoto) : PhotoPreparation
    data class Failed(val error: PhotoError) : PhotoPreparation
}

/**
 * Reads the picked photo ([uri]) and resizes it with [encoder] (1280 px, JPEG, no metadata).
 * Nothing is written or uploaded. Never throws (except cancellation).
 */
suspend fun preparePhoto(uri: String, encoder: PhotoEncoder): PhotoPreparation =
    try {
        PhotoPreparation.Ready(encoder.encode(uri))
    } catch (e: CancellationException) {
        throw e
    } catch (e: PhotoTooLargeException) {
        PhotoPreparation.Failed(PhotoError.TOO_LARGE)
    } catch (e: Exception) {
        PhotoPreparation.Failed(PhotoError.UNREADABLE)
    }

/**
 * Which of the chosen homes the photo reached: written, left to the offline queue (sent when
 * the connection is back), or refused. Household IDs in the order they were sent.
 */
data class PhotoSendResult(
    val sent: List<String> = emptyList(),
    val pending: List<String> = emptyList(),
    val failed: List<String> = emptyList()
)

private enum class WriteOutcome { WRITTEN, PENDING, REFUSED }

/**
 * Writes one resized photo to every chosen home, one home after the other. A refused home
 * does not stop the others. Never throws (except cancellation). iOS: `PhotoSender.swift`.
 */
class PhotoSender(
    private val repository: PhotoRepository,
    private val uploadTimeoutMillis: Long = PHOTO_UPLOAD_TIMEOUT_MILLIS
) {
    /** Sends [photo] to every home in [householdIds], with the few words in [note], if any. */
    suspend fun send(photo: EncodedPhoto, householdIds: List<String>, note: PhotoNote?): PhotoSendResult {
        val outcomes = householdIds.map { it to write(photo, it, note) }
        fun ids(outcome: WriteOutcome) = outcomes.filter { it.second == outcome }.map { it.first }
        return PhotoSendResult(sent = ids(WriteOutcome.WRITTEN), pending = ids(WriteOutcome.PENDING), failed = ids(WriteOutcome.REFUSED))
    }

    private suspend fun write(photo: EncodedPhoto, householdId: String, note: PhotoNote?): WriteOutcome =
        try {
            val written = withTimeoutOrNull(uploadTimeoutMillis) { repository.add(householdId, photo, note) }
            if (written == null) WriteOutcome.PENDING else WriteOutcome.WRITTEN
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WriteOutcome.REFUSED
        }
}

/**
 * One calm sentence per kind of result, naming the one home ("Sent to Mom.") or counting the
 * frames ("Sent to 2 home frames."), e.g. "Sent to Mom. Couldn't send to Dad. Please try again."
 */
fun photoSendMessage(result: PhotoSendResult, homes: List<Home>): String {
    fun reached(ids: List<String>): String =
        if (ids.size != 1) "${ids.size} home frames" else homes.firstOrNull { it.householdId == ids[0] }?.label ?: "the home frame"
    return listOfNotNull(
        result.sent.takeIf { it.isNotEmpty() }?.let { "Sent to ${reached(it)}." },
        result.pending.takeIf { it.isNotEmpty() }?.let { "Will reach ${reached(it)} when the connection is back." },
        result.failed.takeIf { it.isNotEmpty() }?.let { "Couldn't send to ${reached(it)}. Please try again." }
    ).joinToString(" ")
}

/** Why a picked photo cannot be sent. */
fun photoPrepareMessage(error: PhotoError): String = when (error) {
    PhotoError.TOO_LARGE -> "This photo is too large to send, even after resizing."
    PhotoError.UNREADABLE -> "This photo couldn't be opened."
}

const val PHOTO_REMOVED_TEXT = "Photo removed from the home frame."
const val PHOTO_REMOVE_PENDING_TEXT = "The photo will be removed when the connection is back."
const val PHOTO_REMOVE_FAILED_TEXT = "Couldn't remove the photo. Please try again."
