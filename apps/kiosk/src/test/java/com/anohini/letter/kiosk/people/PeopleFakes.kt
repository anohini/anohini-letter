package com.anohini.letter.kiosk.people

import com.anohini.letter.kiosk.faces.LocalFaces
import com.anohini.letter.kiosk.faces.RegisteredPeople
import com.anohini.letter.kiosk.faces.RegisteredPerson
import com.anohini.letter.kiosk.faces.RegistrationOutcome
import com.anohini.letter.kiosk.faces.isSameFaceName
import com.anohini.letter.kiosk.pictures.PortraitPainter
import com.anohini.letter.kiosk.pictures.StyleReference
import com.anohini.letter.kiosk.pictures.encodePictureBase64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

/** A face photo the fake registry "detects" exactly one face in. */
val ONE_FACE = byteArrayOf(1, 1, 1)

/** A face photo with no face in it. */
val NO_FACE = byteArrayOf(0, 0, 0)

fun base64Of(bytes: ByteArray): String = encodePictureBase64(bytes)

/** The faces registered here: names with their crops, in order; a photo registers only when it is [ONE_FACE]. */
class FakeLocalFaces(vararg names: String) : LocalFaces {
    var faces: List<Pair<String, ByteArray>> = names.map { it to byteArrayOf(7, it.length.toByte()) }
    val registered = mutableListOf<String>()
    val forgotten = mutableListOf<String>()

    override fun people(): RegisteredPeople = RegisteredPeople(faces.mapIndexed { i, (name, _) -> RegisteredPerson(name, "face-$i.jpg") })

    override suspend fun registerPhoto(name: String, jpeg: ByteArray): RegistrationOutcome {
        if (!jpeg.contentEquals(ONE_FACE)) return RegistrationOutcome.NoFace
        registered += name
        val replaced = faces.any { isSameFaceName(it.first, name) }
        faces = if (replaced) faces.map { if (isSameFaceName(it.first, name)) name to jpeg else it } else faces + (name to jpeg)
        return RegistrationOutcome.Saved(name, replaced)
    }

    override fun faceJpeg(name: String): ByteArray? = faces.firstOrNull { isSameFaceName(it.first, name) }?.second

    override fun forget(name: String): Boolean {
        forgotten += name
        val before = faces.size
        faces = faces.filterNot { isSameFaceName(it.first, name) }
        return faces.size < before
    }
}

class MemoryPersonLinkStore(var links: PersonLinks = PersonLinks()) : PersonLinkStore {
    override fun load(): PersonLinks = links

    override fun save(links: PersonLinks) {
        this.links = links
    }
}

/** A write the test confirms ([confirm]) or refuses ([refuse]); [confirmed] writes return at once. */
class FakeWrite(confirmed: Boolean) : PendingWrite {
    private val done = CompletableDeferred<Unit>().also { if (confirmed) it.complete(Unit) }

    fun confirm() {
        done.complete(Unit)
    }

    fun refuse() {
        done.completeExceptionally(IllegalStateException("PERMISSION_DENIED"))
    }

    override suspend fun await() {
        done.await()
    }
}

/**
 * The home's list in memory: writes change [people] and [portraits] at once (as Firestore
 * applies them locally) and are confirmed at once unless [holdWrites]. Reads are emitted
 * from the server unless [fromServer] is false.
 */
class FakePeopleRepository : PeopleRepository {
    val people = MutableStateFlow<PeopleSnapshot?>(null)
    val portraits = MutableStateFlow<PortraitsSnapshot?>(null)
    val savedPeople = mutableListOf<Triple<String, String, ByteArray>>()
    val deleted = mutableListOf<String>()
    val savedPortraits = mutableListOf<Pair<String, ByteArray>>()
    val writes = mutableListOf<FakeWrite>()
    var holdWrites = false
    var fromServer = true
    var clock = 1_000L
    private var nextId = 0

    fun list(vararg listed: RemotePerson) {
        people.value = PeopleSnapshot(listed.toList(), fromServer)
    }

    fun drawn(vararg ids: String) {
        portraits.value = PortraitsSnapshot(ids.associateWith { RemotePortrait(it, "PORTRAIT-$it", 1L) }, fromServer)
    }

    override fun people(householdId: String): Flow<PeopleSnapshot> = people.filterNotNull()

    override fun portraits(householdId: String): Flow<PortraitsSnapshot> = portraits.filterNotNull()

    override fun newPersonId(householdId: String): String = "new${nextId++}"

    override suspend fun savePerson(householdId: String, personId: String, name: String, faceJpeg: ByteArray): PendingWrite {
        savedPeople += Triple(personId, name, faceJpeg)
        val current = people.value?.people.orEmpty().filterNot { it.id == personId }
        people.value = PeopleSnapshot(current + RemotePerson(personId, name, base64Of(faceJpeg), clock++), fromServer)
        return write()
    }

    override suspend fun deletePerson(householdId: String, personId: String): PendingWrite {
        deleted += personId
        people.value = people.value?.let { read -> read.copy(people = read.people.filterNot { it.id == personId }) }
        portraits.value = portraits.value?.let { read -> read.copy(portraits = read.portraits - personId) }
        return write()
    }

    override suspend fun savePortrait(householdId: String, personId: String, jpeg: ByteArray, model: String): PendingWrite {
        savedPortraits += personId to jpeg
        val current = portraits.value?.portraits.orEmpty()
        portraits.value = PortraitsSnapshot(current + (personId to RemotePortrait(personId, base64Of(jpeg), clock++)), fromServer)
        return write()
    }

    private fun write(): FakeWrite = FakeWrite(confirmed = !holdWrites).also { writes += it }
}

/** The image model: records every request's images, in order; draws [reply], or throws [error]. */
class FakePortraitPainter(var reply: ByteArray? = DRAWING, var error: Exception? = null) : PortraitPainter {
    override val modelName: String = "fake-image-model"
    val prompts = mutableListOf<String>()

    /** The images of each request, in the order they were sent. */
    val references = mutableListOf<List<ByteArray>>()
    var gate: CompletableDeferred<Unit>? = null

    /** The face photo of each request: the first image, before the style reference. */
    val photos: List<ByteArray>
        get() = references.map { it.first() }

    override suspend fun paint(prompt: String, references: List<ByteArray>): ByteArray? {
        prompts += prompt
        this.references += references
        gate?.await()
        error?.let { throw it }
        return reply
    }

    companion object {
        val DRAWING = byteArrayOf(-1, -40, 42)
    }
}

/** The bundled style-reference drawing: [STYLE], or [error] when it cannot be read. */
class FakeStyleReference(var error: Exception? = null) : StyleReference {
    var reads = 0

    override fun jpeg(): ByteArray {
        reads++
        error?.let { throw it }
        return STYLE.copyOf()
    }

    companion object {
        val STYLE = byteArrayOf(-1, -40, 77, 77)
    }
}
