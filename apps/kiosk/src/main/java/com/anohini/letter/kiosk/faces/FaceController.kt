package com.anohini.letter.kiosk.faces

import android.graphics.Bitmap
import android.util.Log
import com.anohini.letter.kiosk.motion.FrameRequests
import com.anohini.letter.kiosk.motion.awaitNext
import com.anohini.letter.kiosk.pictures.CharacterPictures
import com.anohini.letter.kiosk.pictures.DrawOutcome
import com.anohini.letter.kiosk.pictures.PictureErrorKind
import com.anohini.letter.kiosk.pictures.PictureState
import com.anohini.letter.kiosk.pictures.cleared
import com.anohini.letter.kiosk.pictures.encodeCharacterPhoto
import com.anohini.letter.kiosk.pictures.finished
import com.anohini.letter.kiosk.pictures.isDrawing
import com.anohini.letter.kiosk.pictures.started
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

/** What the People panel and its dialogs show. [message] is the last outcome, shown until cleared. */
data class FaceUiState(
    val people: RegisteredPeople = RegisteredPeople(),
    val busy: Boolean = false,
    val message: String? = null,
    /** True right after a face was saved, so the dialog can offer "Done". */
    val saved: Boolean = false,
    /**
     * The drawing for Ano's pictures after a shot taken with drawing on ([FaceController.remember]):
     * idle, drawing, drawn or failed. Cleared with [message]; a drawing in progress stays.
     */
    val picture: PictureState = PictureState.Idle
)

/** One "Add a person" shot: how registering it went, and the shot as sent for the drawing (in memory only). */
private class Shot(val outcome: RegistrationOutcome, val photo: ByteArray?)

/**
 * The People panel's work: adding a person ("Add a person": a name and one face),
 * forgetting one, their face crops, and the debug sample import. Work runs on its own
 * background scope; call [close] when the owner is cleared.
 * [sampleDirectory] is non-null only in debug builds. [pictures] draws the person's
 * picture character from the shot when asked ([remember] with drawInPictures); null: never.
 */
class FaceController(
    private val registry: FaceRegistry,
    private val frames: FrameRequests<Bitmap>,
    val sampleDirectory: File?,
    private val pictures: CharacterPictures? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(FaceUiState())
    val state: StateFlow<FaceUiState> = _state.asStateFlow()

    init {
        launchWork { refreshPeople() }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, saved = false, picture = it.picture.cleared()) }
    }

    /**
     * Validates the name, takes the next camera frame, and registers the one face in it.
     * With [drawInPictures] (the person's OK to be in Ano's pictures), a registered shot is
     * also sent once to the cloud to draw their picture character ([FaceUiState.picture]);
     * the shot is held in memory only and dropped after that one call, and the drawing
     * replaces anyone else's. A shot for the pictures is ignored while a drawing runs.
     */
    fun remember(rawName: String, drawInPictures: Boolean = false) {
        val current = _state.value
        if (current.busy) return
        if (drawInPictures && current.picture.isDrawing) return
        if (sanitizeFaceName(rawName) == null) {
            show(RegistrationOutcome.InvalidName)
            return
        }
        val drawer = pictures?.takeIf { drawInPictures }
        launchWork {
            if (registry.isFullFor(rawName)) {
                show(RegistrationOutcome.Full)
                return@launchWork
            }
            val frame = frames.awaitNext(FRAME_TIMEOUT_MILLIS) { it.recycle() }
            if (frame == null) {
                show(RegistrationOutcome.NoFrame)
                return@launchWork
            }
            val shot = try {
                registerShot(rawName, frame, withPhoto = drawer != null)
            } finally {
                // Only the face crop is kept (and, for a drawing, the shot in memory); the frame is discarded here.
                frame.recycle()
            }
            show(shot.outcome)
            val saved = shot.outcome as? RegistrationOutcome.Saved
            if (drawer != null && saved != null) startDrawing(drawer, saved.name, shot.photo)
        }
    }

    /** Forgets [name]; if they are the one in Ano's pictures, their drawing is deleted (consent withdrawn). */
    fun forget(name: String) {
        launchWork {
            registry.forget(name)
            pictures?.forgotten(name, registry.people())
        }
    }

    /**
     * Quietly brings "who is in Ano's pictures" up to date with `character/main` (a family
     * phone may have removed it; a withdrawn drawing whose delete failed is deleted now).
     * Reads nothing while nobody is in the pictures. Call when People opens.
     */
    fun checkPictures() {
        val drawer = pictures ?: return
        scope.launch {
            try {
                drawer.check(registry.people())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not check Ano's pictures", e)
            }
            refreshPeopleQuietly()
        }
    }

    /** [person]'s face crop for the People panel, read off the main thread; null if unreadable. */
    suspend fun loadFace(person: RegisteredPerson): Bitmap? = withContext(Dispatchers.IO) {
        try {
            registry.loadFace(person)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "A face crop could not be read", e)
            null
        }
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
        registry.close()
    }

    private fun show(outcome: RegistrationOutcome) {
        _state.update { it.copy(message = outcome.message, saved = outcome is RegistrationOutcome.Saved) }
    }

    /** Registers [frame]; with [withPhoto], a saved one also gives the shot as sent for the drawing. */
    private suspend fun registerShot(rawName: String, frame: Bitmap, withPhoto: Boolean): Shot {
        val outcome = registry.register(rawName, frame)
        val photo = if (withPhoto && outcome is RegistrationOutcome.Saved) characterPhotoOf(frame) else null
        return Shot(outcome, photo)
    }

    private fun characterPhotoOf(frame: Bitmap): ByteArray? =
        try {
            encodeCharacterPhoto(frame)
        } catch (e: Exception) {
            Log.w(TAG, "The shot could not be encoded for the drawing", e)
            null
        }

    /** Draws [name]'s character in the background (not busy); [photo] is dropped once the one call returns. */
    private fun startDrawing(drawer: CharacterPictures, name: String, photo: ByteArray?) {
        _state.update { it.copy(picture = it.picture.started(name)) }
        scope.launch {
            val outcome = if (photo == null) DrawOutcome.Failed(PictureErrorKind.NO_PHOTO) else drawer.draw(name, photo)
            _state.update { it.copy(picture = it.picture.finished(name, outcome)) }
            refreshPeopleQuietly()
        }
    }

    private fun refreshPeople() {
        val people = registry.people()
        val shown = people.withInPictures(pictures?.shownInPictures(people))
        _state.update { it.copy(people = shown) }
    }

    private fun refreshPeopleQuietly() {
        runCatching { refreshPeople() }.onFailure { Log.w(TAG, "Could not list faces", it) }
    }

    /** Runs [block] marked busy, then refreshes the people; failures become a calm message. */
    private fun launchWork(block: suspend () -> Unit) {
        _state.update { it.copy(busy = true, message = null, saved = false, picture = it.picture.cleared()) }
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
