package com.anohini.letter.family.photos

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class FakePhotoEncoder : PhotoEncoder {
    var failures: Map<String, Exception> = emptyMap()
    val encoded = mutableListOf<String>()

    override suspend fun encode(uri: String): EncodedPhoto {
        failures[uri]?.let { throw it }
        encoded += uri
        return EncodedPhoto(jpeg = ByteArray(16), width = 1280, height = 960)
    }
}

class FakePhotoRepository : PhotoRepository {
    var failure: Exception? = null
    var hangs = false
    val added = mutableListOf<Pair<String, EncodedPhoto>>()

    /** The note written with each photo in [added], in the same order. */
    val addedNotes = mutableListOf<PhotoNote?>()
    val deleted = mutableListOf<Pair<String, String>>()
    val recentFlow = MutableSharedFlow<List<SentPhoto>>(replay = 1)

    override suspend fun add(householdId: String, photo: EncodedPhoto, note: PhotoNote?) {
        if (hangs) awaitCancellation()
        failure?.let { throw it }
        added += householdId to photo
        addedNotes += note
    }

    override fun recent(householdId: String): Flow<List<SentPhoto>> = recentFlow

    override suspend fun delete(householdId: String, photoId: String) {
        failure?.let { throw it }
        deleted += householdId to photoId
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
