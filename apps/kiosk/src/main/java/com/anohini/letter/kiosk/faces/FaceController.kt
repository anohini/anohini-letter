package com.anohini.letter.kiosk.faces

import android.graphics.Bitmap
import android.util.Log
import com.anohini.letter.kiosk.motion.FrameRequests
import com.anohini.letter.kiosk.motion.awaitNext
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
    val saved: Boolean = false
)

/**
 * The People panel's work: adding a person ("Add a person": a name and one face),
 * forgetting one, their face crops, and the debug sample import. Work runs on its own
 * background scope; call [close] when the owner is cleared.
 * [sampleDirectory] is non-null only in debug builds.
 */
class FaceController(
    private val registry: FaceRegistry,
    private val frames: FrameRequests<Bitmap>,
    val sampleDirectory: File?
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(FaceUiState())
    val state: StateFlow<FaceUiState> = _state.asStateFlow()

    init {
        launchWork { refreshPeople() }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, saved = false) }
    }

    /** Validates the name, takes the next camera frame, and registers the one face in it. */
    fun remember(rawName: String) {
        if (_state.value.busy) return
        if (sanitizeFaceName(rawName) == null) {
            show(RegistrationOutcome.InvalidName)
            return
        }
        launchWork {
            if (registry.isFullFor(rawName)) {
                show(RegistrationOutcome.Full)
                return@launchWork
            }
            val frame = frames.awaitNext(FRAME_TIMEOUT_MILLIS) { it.recycle() }
            val result = if (frame == null) {
                RegistrationOutcome.NoFrame
            } else {
                try {
                    registry.register(rawName, frame)
                } finally {
                    // Only the face crop is kept; the source frame is discarded here.
                    frame.recycle()
                }
            }
            show(result)
        }
    }

    fun forget(name: String) {
        launchWork { registry.forget(name) }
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

    private fun refreshPeople() {
        val people = registry.people()
        _state.update { it.copy(people = people) }
    }

    /** Runs [block] marked busy, then refreshes the people; failures become a calm message. */
    private fun launchWork(block: suspend () -> Unit) {
        _state.update { it.copy(busy = true, message = null, saved = false) }
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Face operation failed", e)
                show(RegistrationOutcome.Failed)
            } finally {
                runCatching { refreshPeople() }.onFailure { Log.w(TAG, "Could not list faces", it) }
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
