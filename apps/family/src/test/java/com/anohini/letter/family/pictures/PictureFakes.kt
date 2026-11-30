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

/** The bundled style-reference drawing: [STYLE], or [error] when it cannot be read. */
class FakeStyleReference(var error: Exception? = null) : StyleReference {
    override fun jpeg(): ByteArray {
        error?.let { throw it }
        return STYLE.copyOf()
    }

    companion object {
        val STYLE = byteArrayOf(-1, -40, 77, 77)
    }
}

/** Whether [references] carries the fake style reference anywhere. */
fun carriesStyle(references: List<ByteArray>): Boolean = references.any { it.contentEquals(FakeStyleReference.STYLE) }

class FakePictureRepository : PictureRepository {
    val illustrationFlow = MutableSharedFlow<List<Illustration>>(replay = 1)

    /** (householdId, day) to picture. */
    var stored: Map<Pair<String, LocalDate>, Illustration> = emptyMap()
    var findFailure: Exception? = null
    var createFailure: Exception? = null
    /** Simulates another phone having drawn the day just before us. */
    var theirsOnCreateFailure: Illustration? = null

    val created = mutableListOf<Pair<String, Illustration>>()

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
