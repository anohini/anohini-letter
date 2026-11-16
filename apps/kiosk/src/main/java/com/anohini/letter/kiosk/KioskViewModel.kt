package com.anohini.letter.kiosk

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.toEntry
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "KioskViewModel"

/**
 * Caption pipeline state holder: frame -> caption -> in-memory timeline.
 * Captions stay in memory for this increment (Firestore upload comes next).
 */
class KioskViewModel(
    private val engine: CaptionEngine,
    captionIntervalMillis: Long,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _state = MutableStateFlow(KioskUiState())
    val state: StateFlow<KioskUiState> = _state.asStateFlow()

    /** Shared with the camera analyzer: one caption in flight, at most one attempt per interval. */
    val gate = CaptureGate(InferenceThrottle(captionIntervalMillis, SystemClock::elapsedRealtime))

    /** Debug only: caption the next camera frame, bypassing the throttle. */
    fun requestImmediateCapture() {
        gate.requestForced()
    }

    fun onCameraError(error: Exception) {
        Log.w(TAG, "Camera could not start", error)
        _state.update { it.withError("Camera could not start.") }
    }

    /**
     * Called on the analysis thread after [gate] admitted a frame.
     * Takes ownership of [frame]: it is recycled as soon as captioning ends.
     */
    fun onFrameCaptured(frame: Bitmap) {
        val capturedAtMillis = wallClock()
        _state.update { it.captioningStarted() }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val result = engine.caption(frame)
                _state.update { it.withCaption(result.toEntry(newId(), capturedAtMillis)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Caption failed", e)
                _state.update { it.withError(describe(e)) }
            } finally {
                // Image discarded after captioning: the frame is freed here and was never
                // written to disk or kept anywhere. Only the sentence survives.
                frame.recycle()
                gate.finish()
            }
        }
    }

    private fun describe(error: Exception): String =
        listOfNotNull(error.javaClass.simpleName, error.message).joinToString(": ")
}
