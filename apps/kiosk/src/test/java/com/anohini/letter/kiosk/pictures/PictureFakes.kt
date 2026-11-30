package com.anohini.letter.kiosk.pictures

/** The image model: records every call; answers [reply], or throws [error]. */
class FakeCharacterPainter(
    var reply: ByteArray? = DRAWING,
    var error: Exception? = null
) : CharacterPainter {
    val calls = mutableListOf<Pair<String, ByteArray>>()

    override suspend fun paint(prompt: String, photoJpeg: ByteArray): ByteArray? {
        calls += prompt to photoJpeg
        error?.let { throw it }
        return reply
    }

    companion object {
        val DRAWING = byteArrayOf(-1, -40, 42)
    }
}

/** `character/main`: [own] while a drawing this terminal wrote is there. */
class FakeCharacterRepository(var own: Boolean = false) : CharacterRepository {
    val saved = mutableListOf<Pair<String, ByteArray>>()
    val removed = mutableListOf<String>()
    var reads = 0
    var saveError: Exception? = null
    var removeError: Exception? = null
    var readError: Exception? = null

    override suspend fun save(householdId: String, jpeg: ByteArray) {
        saveError?.let { throw it }
        saved += householdId to jpeg
        own = true
    }

    override suspend fun remove(householdId: String) {
        removeError?.let { throw it }
        removed += householdId
        own = false
    }

    override suspend fun isOwn(householdId: String): Boolean {
        reads++
        readError?.let { throw it }
        return own
    }
}

class MemoryPictureMarkStore(var mark: PictureMark? = null) : PictureMarkStore {
    var saveError: Exception? = null

    override fun load(): PictureMark? = mark

    override fun save(mark: PictureMark) {
        saveError?.let { throw it }
        this.mark = mark
    }

    override fun clear() {
        mark = null
    }
}
