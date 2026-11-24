package com.anohini.letter.family.photos

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** The photo picker allows this many at once; extra items are ignored. */
const val MAX_PHOTOS_PER_SEND = 5

/**
 * A write still pending after this long is left to Firestore's offline queue
 * (it is sent when the connection is back) and reported as pending.
 */
const val PHOTO_UPLOAD_TIMEOUT_MILLIS = 45_000L

data class PhotoSendReport(
    val sent: Int = 0,
    val pending: Int = 0,
    val tooLarge: Int = 0,
    val failed: Int = 0
) {
    operator fun plus(other: PhotoSendReport) = PhotoSendReport(
        sent = sent + other.sent,
        pending = pending + other.pending,
        tooLarge = tooLarge + other.tooLarge,
        failed = failed + other.failed
    )
}

/** Re-encodes and writes picked photos one by one. Never throws (except cancellation). */
class PhotoSender(
    private val encoder: PhotoEncoder,
    private val repository: PhotoRepository,
    private val uploadTimeoutMillis: Long = PHOTO_UPLOAD_TIMEOUT_MILLIS
) {
    /** Sends [uris]; the few words in [note], if any, go with every photo of this send. */
    suspend fun send(
        householdId: String,
        uris: List<String>,
        note: PhotoNote? = null,
        onProgress: (done: Int, total: Int) -> Unit
    ): PhotoSendReport {
        val batch = uris.take(MAX_PHOTOS_PER_SEND)
        onProgress(0, batch.size)
        return batch.foldIndexed(PhotoSendReport()) { index, report, uri ->
            val next = report + sendOne(householdId, uri, note)
            onProgress(index + 1, batch.size)
            next
        }
    }

    private suspend fun sendOne(householdId: String, uri: String, note: PhotoNote?): PhotoSendReport =
        try {
            val photo = encoder.encode(uri)
            val written = withTimeoutOrNull(uploadTimeoutMillis) { repository.add(householdId, photo, note) }
            if (written == null) PhotoSendReport(pending = 1) else PhotoSendReport(sent = 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PhotoTooLargeException) {
            PhotoSendReport(tooLarge = 1)
        } catch (e: Exception) {
            PhotoSendReport(failed = 1)
        }
}

/** One calm sentence per kind of result, e.g. "2 photos sent to the home frame." */
fun photoSendMessage(report: PhotoSendReport): String = listOfNotNull(
    report.sent.takeIf { it > 0 }?.let { "${photos(it)} sent to the home frame." },
    report.pending.takeIf { it > 0 }?.let { "${photos(it)} will be sent when the connection is back." },
    report.tooLarge.takeIf { it > 0 }?.let { "${photos(it)} ${wasOrWere(it)} too large to send, even after resizing." },
    report.failed.takeIf { it > 0 }?.let { "${photos(it)} couldn't be sent. Please try again." }
).joinToString(" ")

private fun photos(count: Int): String = if (count == 1) "1 photo" else "$count photos"

private fun wasOrWere(count: Int): String = if (count == 1) "was" else "were"

const val PHOTO_REMOVED_TEXT = "Photo removed from the home frame."
const val PHOTO_REMOVE_PENDING_TEXT = "The photo will be removed when the connection is back."
const val PHOTO_REMOVE_FAILED_TEXT = "Couldn't remove the photo. Please try again."
