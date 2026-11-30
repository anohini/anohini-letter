package com.anohini.letter.kiosk.faces

import android.graphics.Bitmap
import android.util.Log
import com.anohini.letter.kiosk.motion.FrameRequests
import com.anohini.letter.kiosk.motion.awaitNext
import com.anohini.letter.kiosk.people.HomePerson
import com.anohini.letter.kiosk.people.ImageRef
import com.anohini.letter.kiosk.people.PeopleSync
import com.anohini.letter.kiosk.people.PersonLinks
import com.anohini.letter.kiosk.people.homePeople
import com.anohini.letter.kiosk.photos.decodeSampled
import com.anohini.letter.kiosk.pictures.decodePictureBase64
import com.anohini.letter.kiosk.pictures.encodeFacePhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "FaceController"

/** How long "Take photo" waits for the next camera frame. */
private const val FRAME_TIMEOUT_MILLIS = 5_000L

/**
 * What the People panel and its dialogs show. [people] is the home's people (registered here,
 * then the ones only the home's list has), each with their face crop, stored photo and
 * portrait. [message] is the last outcome, shown until cleared.
 */
data class FaceUiState(
    val people: List<HomePerson> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
    /** True right after a face was saved, so "Add a person" can go on to the person's card. */
    val saved: Boolean = false,
    /** The name just remembered by "Add a person", as stored; null otherwise. */
    val addedName: String? = null,
    /** A family phone is paired: Ano can draw ("Draw again" works). */
    val canDraw: Boolean = false
) {
    fun find(name: String): HomePerson? = people.firstOrNull { isSameFaceName(it.name, name) }

    /** No new person fits ([MAX_FACES]): the home has its four people. */
    fun isFullFor(name: String): Boolean = people.size >= MAX_FACES && find(name) == null
}

/** One "Add a person" shot: how registering it went, and the shot's face photo (in memory only). */
private class Shot(val outcome: RegistrationOutcome, val photo: ByteArray?)

/**
 * The People panel's work: adding a person ("Add a person": a name and one face; the shot's
 * head-and-shoulders face photo goes to the home's list and Ano draws them, once a family
 * phone is paired), forgetting one, drawing one again, their face crops and pictures, and the
 * debug sample import. Work runs on its own background scope; call [close] when the owner is
 * cleared. [sampleDirectory] is non-null only in debug builds. [people] keeps this terminal in
 * step with the home's list; null: faces stay on this terminal only.
 */
class FaceController(
    private val registry: FaceRegistry,
    private val frames: FrameRequests<Bitmap>,
    val sampleDirectory: File?,
    private val people: PeopleSync? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(FaceUiState())
    val state: StateFlow<FaceUiState> = _state.asStateFlow()

    init {
        launchWork { refreshPeople() }
        people?.let { sync -> scope.launch { sync.state.collect { refreshPeopleQuietly() } } }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, saved = false, addedName = null) }
    }

    /**
     * Validates the name, takes the next camera frame, and registers the one face in it.
     * Taking the photo is the person's OK: once paired, the shot's face photo (held in memory
     * only) goes to the home's list and Ano draws their portrait from it.
     */
    fun remember(rawName: String) {
        if (_state.value.busy) return
        if (sanitizeFaceName(rawName) == null) {
            show(RegistrationOutcome.InvalidName)
            return
        }
        launchWork {
            if (registry.isFullFor(rawName) || _state.value.isFullFor(rawName)) {
                show(RegistrationOutcome.Full)
                return@launchWork
            }
            val frame = frames.awaitNext(FRAME_TIMEOUT_MILLIS) { it.recycle() }
            if (frame == null) {
                show(RegistrationOutcome.NoFrame)
                return@launchWork
            }
            val shot = try {
                registerShot(rawName, frame)
            } finally {
                // Only the face crop is kept (and the face photo, in memory); the frame is discarded here.
                frame.recycle()
            }
            val saved = shot.outcome as? RegistrationOutcome.Saved
            if (saved != null) people?.added(saved.name, shot.photo)
            refreshPeopleQuietly()
            show(shot.outcome)
        }
    }

    /** Forgets [name] here and, through the home's list, on the family's phones (photo and portrait). */
    fun forget(name: String) {
        launchWork {
            val sync = people
            if (sync == null) registry.forget(name) else sync.forget(name)
        }
    }

    /** Ano draws [name] again from their stored photo (sent to the cloud once more). */
    fun drawAgain(name: String) {
        people?.drawAgain(name)
    }

    /** [person]'s face crop on this terminal, read off the main thread; null if there is none or it is unreadable. */
    suspend fun loadFace(person: HomePerson): Bitmap? {
        val key = person.faceKey ?: return null
        return withContext(Dispatchers.IO) {
            quietly("A face crop could not be read") { registry.loadFace(person.name, key) }
        }
    }

    /** A stored photo or portrait, decoded about [edgePx] on its short edge, off the main thread; null if unreadable. */
    suspend fun loadImage(image: ImageRef, edgePx: Int): Bitmap? = withContext(Dispatchers.Default) {
        quietly("A picture could not be decoded") { decodePictureBase64(image.base64)?.let { decodeSampled(it, edgePx, edgePx) } }
    }

    fun importSamples() {
        val directory = sampleDirectory ?: return
        if (_state.value.busy) return
        launchWork {
            val summary = importSampleFaces(directory, registry)
            _state.update { it.copy(message = summary.message(directory.absolutePath)) }
        }
    }

    fun close() {
        scope.cancel()
        people?.close()
        registry.close()
    }

    private fun show(outcome: RegistrationOutcome) {
        val saved = outcome as? RegistrationOutcome.Saved
        _state.update { it.copy(message = outcome.message, saved = saved != null, addedName = saved?.name) }
    }

    /** Registers [frame]; a saved one also gives the shot's head-and-shoulders face photo. */
    private suspend fun registerShot(rawName: String, frame: Bitmap): Shot {
        val outcome = registry.register(rawName, frame)
        val saved = outcome as? RegistrationOutcome.Saved ?: return Shot(outcome, null)
        val photo = quietly("The shot could not be made into a face photo") { encodeFacePhoto(frame, saved.face) }
        return Shot(outcome, photo)
    }

    private fun refreshPeople() {
        val sync = people?.state?.value
        val home = homePeople(
            local = registry.people(),
            links = sync?.links ?: PersonLinks(),
            remote = sync?.people,
            portraits = sync?.portraits,
            drawing = sync?.drawing.orEmpty(),
            failed = sync?.failed.orEmpty()
        )
        _state.update { it.copy(people = home, canDraw = sync?.paired == true) }
    }

    private fun refreshPeopleQuietly() {
        runCatching { refreshPeople() }.onFailure { Log.w(TAG, "Could not list faces", it) }
    }

    private inline fun <T> quietly(message: String, block: () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, message, e)
            null
        }

    /** Runs [block] marked busy, then refreshes the people; failures become a calm message. */
    private fun launchWork(block: suspend () -> Unit) {
        _state.update { it.copy(busy = true, message = null, saved = false, addedName = null) }
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Face operation failed", e)
                show(RegistrationOutcome.Failed)
            } finally {
                refreshPeopleQuietly()
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
