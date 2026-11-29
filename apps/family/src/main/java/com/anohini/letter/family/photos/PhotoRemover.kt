package com.anohini.letter.family.photos

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** A Firestore batched write takes at most this many operations. */
const val PHOTO_BATCH_LIMIT = 500

/** [ids] in order, cut into batches of at most [limit] (at least one per batch). */
fun photoBatches(ids: List<String>, limit: Int = PHOTO_BATCH_LIMIT): List<List<String>> = ids.chunked(maxOf(limit, 1))

/**
 * Which of the photos were taken off a frame: written, left to the offline queue (sent when
 * the connection is back; they are gone from the phone's view already), or refused. Photo
 * IDs in the order they were given.
 */
data class PhotoRemoveResult(
    val removed: List<String> = emptyList(),
    val pending: List<String> = emptyList(),
    val failed: List<String> = emptyList()
) {
    val total: Int
        get() = removed.size + pending.size + failed.size
}

private enum class BatchOutcome { WRITTEN, PENDING, REFUSED }

/**
 * Takes photos off a home's frame in batched writes of at most [batchLimit], one batch after
 * the other; a refused batch does not stop the others. Never throws (except cancellation).
 * iOS: `PhotoRemover.swift`.
 */
class PhotoRemover(
    private val repository: PhotoRepository,
    private val batchLimit: Int = PHOTO_BATCH_LIMIT,
    private val timeoutMillis: Long = PHOTO_DELETE_TIMEOUT_MILLIS
) {
    /** Deletes [photoIds] (each once) from [householdId]'s photos. */
    suspend fun remove(photoIds: List<String>, householdId: String): PhotoRemoveResult {
        val outcomes = photoBatches(photoIds.distinct(), batchLimit).map { it to write(it, householdId) }
        fun ids(outcome: BatchOutcome) = outcomes.filter { it.second == outcome }.flatMap { it.first }
        return PhotoRemoveResult(removed = ids(BatchOutcome.WRITTEN), pending = ids(BatchOutcome.PENDING), failed = ids(BatchOutcome.REFUSED))
    }

    private suspend fun write(batch: List<String>, householdId: String): BatchOutcome =
        try {
            val written = withTimeoutOrNull(timeoutMillis) { repository.delete(householdId, batch) }
            if (written == null) BatchOutcome.PENDING else BatchOutcome.WRITTEN
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BatchOutcome.REFUSED
        }
}

/** One calm line after taking photos off; null when all were taken off. */
fun photoRemoveMessage(result: PhotoRemoveResult): String? {
    val done = result.removed.size + result.pending.size
    if (result.failed.isEmpty()) {
        if (result.pending.isEmpty()) return null
        return if (done == 1) "It will be taken off when the connection is back." else "They will be taken off when the connection is back."
    }
    if (done == 0) {
        return if (result.failed.size == 1) "Couldn't take it off. Try again." else "Couldn't take them off. Try again."
    }
    return "$done of ${result.total} taken off. Try again for the rest."
}
