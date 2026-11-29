package com.anohini.letter.family.pictures

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.time.LocalDate

class FakePicturePainter : PicturePainter {
    override val modelName: String = "test-image-model"
    var reply: ByteArray? = byteArrayOf(-1, -40, 7, 7)
    var failure: Exception? = null
    val requests = mutableListOf<PaintRequest>()

    override suspend fun paint(request: PaintRequest): ByteArray? {
        requests += request
        failure?.let { throw it }
        return reply
    }
}

class FakePictureRepository : PictureRepository {
    val characterFlow = MutableSharedFlow<CharacterImage?>(replay = 1)
    val illustrationFlow = MutableSharedFlow<List<Illustration>>(replay = 1)

    /** (householdId, day) to picture. */
    var stored: Map<Pair<String, LocalDate>, Illustration> = emptyMap()
    var findFailure: Exception? = null
    var createFailure: Exception? = null
    /** Simulates another phone having drawn the day just before us. */
    var theirsOnCreateFailure: Illustration? = null
    var saveFailure: Exception? = null
    var removeFailure: Exception? = null

    val created = mutableListOf<Pair<String, Illustration>>()
    val savedCharacters = mutableListOf<Pair<String, ByteArray>>()
    val removed = mutableListOf<String>()

    override fun character(householdId: String): Flow<CharacterImage?> = characterFlow

    override suspend fun saveCharacter(householdId: String, jpeg: ByteArray) {
        saveFailure?.let { throw it }
        savedCharacters += householdId to jpeg
    }

    override suspend fun removeCharacter(householdId: String) {
        removeFailure?.let { throw it }
        removed += householdId
    }

    override fun illustrations(householdId: String): Flow<List<Illustration>> = illustrationFlow

    override suspend fun findIllustration(householdId: String, day: LocalDate): Illustration? {
        findFailure?.let { throw it }
        return stored[householdId to day]
    }

    override suspend fun createIllustration(householdId: String, illustration: Illustration) {
        createFailure?.let { failure ->
            theirsOnCreateFailure?.let { stored = stored + ((householdId to illustration.day) to it) }
            throw failure
        }
        created += householdId to illustration
        stored = stored + ((householdId to illustration.day) to illustration)
    }
}
