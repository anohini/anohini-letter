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
    val deleted = mutableListOf<Pair<String, String>>()
    val recentFlow = MutableSharedFlow<List<SentPhoto>>(replay = 1)

    override suspend fun add(householdId: String, photo: EncodedPhoto) {
        if (hangs) awaitCancellation()
        failure?.let { throw it }
        added += householdId to photo
    }

    override fun recent(householdId: String): Flow<List<SentPhoto>> = recentFlow

    override suspend fun delete(householdId: String, photoId: String) {
        failure?.let { throw it }
        deleted += householdId to photoId
    }
}
