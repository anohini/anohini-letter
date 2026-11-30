package com.anohini.letter.family.people

import com.anohini.letter.family.photos.EncodedPhoto
import com.anohini.letter.family.photos.PhotoEncoder
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** A small JPEG (the SOI marker first), as a stored face or portrait. */
fun jpegOf(vararg body: Int): ByteArray = byteArrayOf(-1, -40) + body.map { it.toByte() }.toByteArray()

fun personOf(id: String, name: String, addedBy: String = "kiosk-uid", addedAt: Long? = 1_000L, face: ByteArray = jpegOf(id.length)) =
    Person(id, name, face, addedBy, addedAt)

/** Records every write; a failure set for an operation throws instead; [hangAdds] never answers. */
class FakePeopleRepository : PeopleRepository {
    val peopleFlow = MutableSharedFlow<List<Person>>(replay = 1)
    val portraitFlow = MutableSharedFlow<List<Portrait>>(replay = 1)
    var kiosk: String? = "kiosk-uid"
    var kioskFailure: Exception? = null
    var addFailure: Exception? = null
    var saveFailure: Exception? = null
    var removeFailure: Exception? = null
    var hangAdds = false
    var nextId = "p-new"

    /** (householdId, name, face) per person written. */
    val added = mutableListOf<Triple<String, String, ByteArray>>()
    val savedPortraits = mutableListOf<Pair<String, Portrait>>()
    val removed = mutableListOf<Pair<String, String>>()

    override fun people(householdId: String): Flow<List<Person>> = peopleFlow

    override fun portraits(householdId: String): Flow<List<Portrait>> = portraitFlow

    override suspend fun kioskUid(householdId: String): String? {
        kioskFailure?.let { throw it }
        return kiosk
    }

    override suspend fun addPerson(householdId: String, name: String, face: ByteArray): String {
        addFailure?.let { throw it }
        if (hangAdds) awaitCancellation()
        added += Triple(householdId, name, face)
        return nextId
    }

    override suspend fun savePortrait(householdId: String, portrait: Portrait) {
        saveFailure?.let { throw it }
        savedPortraits += householdId to portrait
    }

    override suspend fun removePerson(householdId: String, personId: String) {
        removeFailure?.let { throw it }
        removed += householdId to personId
    }
}

/** Encodes any URI to [result]; a URI in [failures] throws its exception instead. */
class FakeFaceEncoder : PhotoEncoder {
    var result = EncodedPhoto(jpegOf(1, 2, 3), 600, 768)
    var failures: Map<String, Exception> = emptyMap()
    val encoded = mutableListOf<String>()

    override suspend fun encode(uri: String): EncodedPhoto {
        failures[uri]?.let { throw it }
        encoded += uri
        return result
    }
}
