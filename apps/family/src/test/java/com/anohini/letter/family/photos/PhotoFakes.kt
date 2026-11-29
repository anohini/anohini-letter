package com.anohini.letter.family.photos

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Encodes any URI; a URI in [failures] throws its exception instead. */
class FakePhotoEncoder : PhotoEncoder {
    var failures: Map<String, Exception> = emptyMap()
    val encoded = mutableListOf<String>()

    override suspend fun encode(uri: String): EncodedPhoto {
        failures[uri]?.let { throw it }
        encoded += uri
        return RESIZED
    }

    companion object {
        val RESIZED = EncodedPhoto(jpeg = byteArrayOf(1, 2, 3), width = 4, height = 3)
    }
}

/**
 * Records writes; a home in [failing] refuses, a home in [hanging] never answers. A batch of
 * deletes with a photo in [refusedPhotos] is refused, with one in [hangingPhotos] never answers.
 */
class FakePhotoRepository : PhotoRepository {
    var failing: Set<String> = emptySet()
    var hanging: Set<String> = emptySet()
    var refusedPhotos: Set<String> = emptySet()
    var hangingPhotos: Set<String> = emptySet()
    /** Every single delete fails with this. */
    var deleteFailure: Exception? = null

    /** "h1:words" per photo written ("-" without a note). */
    val writes = mutableListOf<String>()
    /** The notes written, in order. */
    val notes = mutableListOf<PhotoNote?>()
    /** "h1:a,b" per batch of deletes written. */
    val deletedBatches = mutableListOf<String>()
    val deleted = mutableListOf<Pair<String, String>>()
    val photoFlows = mutableMapOf<String, MutableSharedFlow<List<SentPhoto>>>()

    fun flowFor(householdId: String): MutableSharedFlow<List<SentPhoto>> = photoFlows.getOrPut(householdId) { MutableSharedFlow(replay = 1) }

    override suspend fun add(householdId: String, photo: EncodedPhoto, note: PhotoNote?) {
        if (householdId in failing) throw RemoteFailure(RemoteErrorKind.DENIED)
        if (householdId in hanging) awaitCancellation()
        writes += "$householdId:${note?.text ?: "-"}"
        notes += note
    }

    override fun photos(householdId: String): Flow<List<SentPhoto>> = flowFor(householdId)

    override suspend fun delete(householdId: String, photoId: String) {
        deleteFailure?.let { throw it }
        deleted += householdId to photoId
    }

    override suspend fun delete(householdId: String, photoIds: List<String>) {
        if (photoIds.any { it in refusedPhotos }) throw RemoteFailure(RemoteErrorKind.DENIED)
        if (photoIds.any { it in hangingPhotos }) awaitCancellation()
        deletedBatches += "$householdId:${photoIds.joinToString(",")}"
    }
}

class FakeSenderNameStore(var name: String? = null) : SenderNameStore {
    var saves = 0

    override fun load(): String? = name

    override fun save(name: String?) {
        this.name = name
        saves++
    }
}
