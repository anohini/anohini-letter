package com.anohini.letter.kiosk.people

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.kiosk.faces.LocalFaces
import com.anohini.letter.kiosk.faces.RegistrationOutcome
import com.anohini.letter.kiosk.pictures.PortraitPainter
import com.anohini.letter.kiosk.pictures.StyleReference
import com.anohini.letter.kiosk.pictures.decodePictureBase64
import com.anohini.letter.kiosk.pictures.fitsFaceField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A failed listener of the home's people or portraits listens again after this long. */
const val PEOPLE_LISTEN_RETRY_MILLIS = 30_000L

/**
 * Where the kiosk stands: its household (null before one exists) and whether a family phone
 * is paired. Nothing is uploaded or drawn before pairing ([canShare]).
 */
data class PeopleHousehold(val householdId: String? = null, val paired: Boolean = false) {
    val canShare: Boolean
        get() = householdId != null && paired
}

/**
 * What the sync knows, for the People screens ([homePeople]): the [links], the last reads of
 * the home's [people] and [portraits] (null until read), who is being drawn ([drawing]) or
 * whose last drawing failed ([failed], both by [personKey]), whether Ano can draw now
 * ([paired]), and [localVersion], bumped whenever the faces registered here change.
 */
data class PeopleSyncState(
    val links: PersonLinks = PersonLinks(),
    val people: PeopleSnapshot? = null,
    val portraits: PortraitsSnapshot? = null,
    val drawing: Set<String> = emptySet(),
    val failed: Set<String> = emptySet(),
    val paired: Boolean = false,
    val localVersion: Int = 0
)

/** Who to draw and from which photo; [personId] null: not in the home's list yet. */
private class DrawTarget(val personId: String?, val name: String, val face: ByteArray)

/** How storing a drawn portrait went: started, dropped (the person was forgotten meanwhile), or failed. */
private sealed interface StoreOutcome {
    class Stored(val write: PendingWrite) : StoreOutcome

    data object Dropped : StoreOutcome

    data object Failed : StoreOutcome
}

/**
 * The home's one list of people, kept in step on this terminal (people-spec, "Kiosk
 * behaviour"): while there is a household, the list is followed ([planSync]): someone added
 * elsewhere is registered here from their face photo, a newer photo is registered again,
 * someone removed elsewhere is forgotten here. Once a family phone is paired (at start too),
 * the backfill ([planBackfill]) puts this terminal's own people into the list and draws
 * everyone still without a portrait, one at a time. "Add a person" ([added]) uploads the
 * shot's face photo and draws the portrait; "Forget" ([forget]) deletes the person and their
 * portrait from the list; "Draw again" ([drawAgain]) draws from the stored photo again.
 *
 * Local faces, links and the writes they start are changed under one lock; writes are
 * confirmed outside it. Drawings run one at a time. Names never go to the image model; only
 * the face photo and then the fixed [styleReference] drawing go, with the shared
 * [characterPrompt]. Never throws but cancellation; failures are logged with [log] (without
 * names).
 */
class PeopleSync(
    private val faces: LocalFaces,
    private val links: PersonLinkStore,
    private val repository: PeopleRepository,
    private val painter: PortraitPainter,
    private val styleReference: StyleReference,
    private val scope: CoroutineScope,
    private val listenRetryMillis: Long = PEOPLE_LISTEN_RETRY_MILLIS,
    private val log: (String, Throwable?) -> Unit = { _, _ -> }
) {
    private val mutex = Mutex()
    private val drawMutex = Mutex()
    private val _state = MutableStateFlow(PeopleSyncState(links = runCatching { links.load() }.getOrDefault(PersonLinks())))
    val state: StateFlow<PeopleSyncState> = _state.asStateFlow()

    @Volatile
    private var household = PeopleHousehold()

    /** Follows [households] (and the home's list while there is one) until cancelled. */
    suspend fun run(households: Flow<PeopleHousehold>) = coroutineScope {
        val current = households.distinctUntilChanged()
            .onEach { now ->
                household = now
                _state.update { it.copy(paired = now.canShare) }
            }
            .stateIn(this)
        current.map { it.householdId }.distinctUntilChanged().collectLatest { householdId ->
            _state.update { it.copy(people = null, portraits = null) }
            if (householdId != null) follow(householdId, current)
        }
    }

    /**
     * [name] was just registered here from an "Add a person" shot; [facePhoto] is the shot's
     * head-and-shoulders face photo, in memory only. Once paired it is uploaded and drawn;
     * before pairing nothing is sent (the backfill uploads the stored crop later).
     */
    fun added(name: String, facePhoto: ByteArray?) {
        _state.update { it.copy(localVersion = it.localVersion + 1) }
        val householdId = household.takeIf { it.canShare }?.householdId ?: return
        val face = facePhoto?.takeIf(::fitsFaceField) ?: faces.faceJpeg(name)
        if (face == null) {
            log("No face photo for a person just added; the backfill tries again", null)
            return
        }
        markDrawing(name)
        scope.launch {
            val personId = upload(householdId, name, face)
            if (personId == null) finishDrawing(name, failed = true) else drawPortrait(householdId, personId, name, face)
        }
    }

    /** Draws [name] again from their stored face photo (the crop here if the list has none). Ignored before pairing or while drawing them. */
    fun drawAgain(name: String) {
        val householdId = household.takeIf { it.canShare }?.householdId ?: return
        if (personKey(name) in _state.value.drawing) return
        markDrawing(name)
        scope.launch {
            val target = guarded("Draw again found no photo") { mutex.withLock { drawTarget(name) } }
            val personId = when {
                target == null -> null
                target.personId != null -> target.personId
                else -> upload(householdId, target.name, target.face)
            }
            if (target == null || personId == null) finishDrawing(name, failed = true) else drawPortrait(householdId, personId, target.name, target.face)
        }
    }

    /**
     * Forgets [name] here, and deletes them and their portrait from the home's list (once
     * there is a household; else at the next backfill). Never throws but cancellation.
     */
    suspend fun forget(name: String) {
        val pending = guarded("A person could not be forgotten") {
            mutex.withLock {
                val current = links.load()
                val listed = _state.value.people?.byName(name)?.takeIf { current.byId(it.id) == null }
                val leaving = current.active(name) ?: listed?.let { PersonLink(it.id, it.name, LinkState.SYNCED) }
                // Noted first, so the delete is owed even if this terminal stops right now.
                leaving?.let { links.save(current.with(it.copy(state = LinkState.FORGOTTEN))) }
                faces.forget(name)
                val write = leaving?.let { link -> household.householdId?.let { link.personId to repository.deletePerson(it, link.personId) } }
                publishLinks(localChanged = true)
                write
            }
        }
        clearDrawState(name)
        pending?.let { (personId, write) -> scope.launch { finishDelete(personId, write) } }
    }

    fun close() {
        scope.cancel()
    }

    private suspend fun follow(householdId: String, households: StateFlow<PeopleHousehold>) = coroutineScope {
        launch { listen("people", { repository.people(householdId) }) { applyPeople(it) } }
        launch { listen("portraits", { repository.portraits(householdId) }) { read -> _state.update { it.copy(portraits = read) } } }
        households.map { it.canShare }.distinctUntilChanged().collectLatest { share -> if (share) backfill(householdId) }
    }

    private suspend fun <T> listen(what: String, source: () -> Flow<T>, onRead: suspend (T) -> Unit) {
        while (true) {
            guarded("The $what listener failed; listening again soon") { source().collect { onRead(it) } }
            delay(listenRetryMillis)
        }
    }

    private suspend fun applyPeople(read: PeopleSnapshot) {
        mutex.withLock {
            val steps = guarded("The home's people could not be compared") { planSync(faces.people().names, links.load(), read) }.orEmpty()
            steps.forEach { step -> guarded("A change to the home's people could not be applied here") { apply(step) } }
            _state.update { it.copy(people = read) }
            guarded("The person links could not be read") { publishLinks(localChanged = steps.isNotEmpty()) }
        }
    }

    /** Under [mutex]. */
    private suspend fun apply(step: SyncStep) {
        when (step) {
            is SyncStep.Register -> {
                registerHere(step.person)
                saveLink(PersonLink(step.person.id, step.person.name, LinkState.SYNCED, step.person.addedAtMillis))
            }
            is SyncStep.Reregister -> {
                registerHere(step.person)
                saveLink(step.link.copy(state = LinkState.SYNCED, faceVersion = step.person.addedAtMillis))
            }
            is SyncStep.Adopt -> saveLink(PersonLink(step.person.id, step.person.name, LinkState.SYNCED, step.person.addedAtMillis))
            is SyncStep.Confirm -> saveLink(step.link.copy(state = LinkState.SYNCED, faceVersion = step.addedAtMillis))
            is SyncStep.ForgetHere -> {
                faces.forget(step.link.name)
                links.save(links.load().without(step.link.personId))
                log("A person was removed from the home's list elsewhere; forgotten here", null)
            }
        }
    }

    /** Their face photo, registered here; one that shows no single face keeps them for portraits only. */
    private suspend fun registerHere(person: RemotePerson) {
        val outcome = decodePictureBase64(person.face)?.let { faces.registerPhoto(person.name, it) }
        if (outcome !is RegistrationOutcome.Saved) {
            log("A face photo from the home's list was not registered here (${outcome?.javaClass?.simpleName ?: "unreadable"}); not named in the notes", null)
        }
    }

    private suspend fun backfill(householdId: String) {
        val people = _state.mapNotNull { it.people?.takeIf(PeopleSnapshot::fromServer) }.first()
        val portraits = _state.mapNotNull { it.portraits?.takeIf(PortraitsSnapshot::fromServer) }.first()
        val plan = guarded("The people backfill could not be planned") {
            mutex.withLock { planBackfill(faces.people().names, links.load(), people, portraits.portraits.keys) }
        } ?: return
        if (plan == BackfillPlan()) return
        log("People backfill: ${plan.deletes.size} to delete, ${plan.uploads.size} to upload, ${plan.draws.size} to draw", null)
        plan.deletes.forEach { deleteAgain(householdId, it) }
        plan.uploads.forEach { uploadAndDraw(householdId, it) }
        plan.draws.forEach { drawMissing(householdId, it) }
        log("People backfill done", null)
    }

    private suspend fun deleteAgain(householdId: String, link: PersonLink) {
        val write = guarded("A forgotten person could not be deleted") { mutex.withLock { repository.deletePerson(householdId, link.personId) } }
        write?.let { finishDelete(link.personId, it) }
    }

    private suspend fun uploadAndDraw(householdId: String, upload: Upload) {
        val face = guarded("A face crop could not be read") { faces.faceJpeg(upload.name) }?.takeIf(::fitsFaceField)
        if (face == null) {
            log("A person registered here has no face crop to upload", null)
            return
        }
        markDrawing(upload.name)
        val personId = upload(householdId, upload.name, face)
        if (personId == null) finishDrawing(upload.name, failed = true) else drawPortrait(householdId, personId, upload.name, face)
    }

    private suspend fun drawMissing(householdId: String, planned: RemotePerson) {
        val now = _state.value
        val person = now.people?.byId(planned.id) ?: return
        if (now.portraits?.portraits?.containsKey(person.id) == true) return
        if (now.links.byId(person.id)?.isActive == false) return
        val face = decodePictureBase64(person.face)
        if (face == null) {
            log("A face photo in the home's list could not be read; no portrait", null)
            return
        }
        drawPortrait(householdId, person.id, person.name, face)
    }

    /** Starts writing [name] into the home's list under [mutex] and confirms it outside; the person's id, or null when it could not start. */
    private suspend fun upload(householdId: String, name: String, face: ByteArray): String? {
        val started = guarded("A person could not be written to the home's list") {
            mutex.withLock {
                val current = links.load()
                val link = current.active(name)
                val personId = link?.personId ?: repository.newPersonId(householdId)
                // The listed name never changes on an update (the rules), whatever its case here.
                val listedName = link?.name ?: name
                links.save(current.with(PersonLink(personId, listedName, LinkState.UPLOADING)))
                publishLinks(localChanged = false)
                personId to repository.savePerson(householdId, personId, listedName, face)
            }
        } ?: return null
        val (personId, write) = started
        scope.launch { confirmUpload(personId, write) }
        return personId
    }

    private suspend fun confirmUpload(personId: String, write: PendingWrite) {
        guarded("The home's list did not take a person; the backfill tries again") {
            write.await()
            mutex.withLock {
                val current = links.load()
                current.byId(personId)?.takeIf { it.state == LinkState.UPLOADING }?.let {
                    links.save(current.with(it.copy(state = LinkState.SYNCED, faceVersion = null)))
                }
                publishLinks(localChanged = false)
            }
        }
    }

    private suspend fun finishDelete(personId: String, write: PendingWrite) {
        guarded("A forgotten person could not be deleted from the home's list; the backfill tries again") {
            write.await()
            mutex.withLock {
                links.save(links.load().without(personId))
                publishLinks(localChanged = false)
            }
        }
    }

    /** Draws and stores one portrait, one drawing at a time; the drawing of someone forgotten meanwhile is dropped. */
    private suspend fun drawPortrait(householdId: String, personId: String, name: String, face: ByteArray) {
        val stored = drawMutex.withLock {
            markDrawing(name)
            val outcome = paint(face)?.let { storePortrait(householdId, personId, it) } ?: StoreOutcome.Failed
            when (outcome) {
                is StoreOutcome.Stored -> finishDrawing(name, failed = false)
                StoreOutcome.Failed -> finishDrawing(name, failed = true)
                StoreOutcome.Dropped -> {
                    log("A person was forgotten while Ano drew them; the drawing is dropped", null)
                    clearDrawState(name)
                }
            }
            outcome as? StoreOutcome.Stored
        } ?: return
        guarded("A portrait could not be stored") { stored.write.await() } ?: markFailed(name)
    }

    /** The face photo first, then the style reference, then the words (the order [characterPrompt] names them in). */
    private suspend fun paint(face: ByteArray): ByteArray? =
        guarded("A portrait could not be drawn") {
            painter.paint(characterPrompt(), listOf(face, styleReference.jpeg()))
                .also { if (it == null) log("The image model drew no portrait", null) }
        }

    private suspend fun storePortrait(householdId: String, personId: String, jpeg: ByteArray): StoreOutcome =
        guarded("A portrait could not be written") {
            mutex.withLock {
                val link = links.load().byId(personId)
                val stillHere = link?.isActive ?: (_state.value.people?.byId(personId) != null)
                if (stillHere) StoreOutcome.Stored(repository.savePortrait(householdId, personId, jpeg, painter.modelName)) else StoreOutcome.Dropped
            }
        } ?: StoreOutcome.Failed

    /** Under [mutex]. */
    private fun drawTarget(name: String): DrawTarget? {
        val listed = _state.value.people
        val link = links.load().active(name)
        val person = link?.let { listed?.byId(it.personId) } ?: listed?.byName(name)
        val personId = link?.personId ?: person?.id
        val face = person?.face?.let(::decodePictureBase64) ?: faces.faceJpeg(name) ?: return null
        return DrawTarget(personId, link?.name ?: person?.name ?: name, face)
    }

    /** Under [mutex]. */
    private fun saveLink(link: PersonLink) {
        links.save(links.load().with(link))
    }

    private fun publishLinks(localChanged: Boolean) {
        val current = links.load()
        _state.update { it.copy(links = current, localVersion = if (localChanged) it.localVersion + 1 else it.localVersion) }
    }

    private fun markDrawing(name: String) {
        val key = personKey(name)
        _state.update { it.copy(drawing = it.drawing + key, failed = it.failed - key) }
    }

    private fun finishDrawing(name: String, failed: Boolean) {
        val key = personKey(name)
        _state.update { it.copy(drawing = it.drawing - key, failed = if (failed) it.failed + key else it.failed - key) }
    }

    private fun markFailed(name: String) {
        _state.update { it.copy(failed = it.failed + personKey(name)) }
    }

    private fun clearDrawState(name: String) {
        val key = personKey(name)
        _state.update { it.copy(drawing = it.drawing - key, failed = it.failed - key) }
    }

    /** [block]'s result, or null (logged) when it fails; cancellation is rethrown. */
    private suspend fun <T> guarded(message: String, block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log(message, e)
            null
        }
}
