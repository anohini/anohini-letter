package com.anohini.letter.kiosk

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.toEntry
import com.anohini.letter.kiosk.faces.FaceController
import com.anohini.letter.kiosk.household.CaptionUploader
import com.anohini.letter.kiosk.household.HouseholdSession
import com.anohini.letter.kiosk.motion.FrameRequests
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.notice.LateWakeUpMonitor
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.photos.PhotoSource
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AutoWriting
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomNight
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.CaptureReason
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.pipeline.TierCooldown
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "KioskViewModel"

/** Wait before re-attaching the photo listener after an error (e.g. offline at start). */
private const val PHOTO_RETRY_DELAY_MILLIS = 30_000L

/**
 * Caption pipeline state holder: frame -> caption -> on-screen timeline -> send
 * decision -> Firestore. Also runs the household's photo frame listener and the
 * late wake-up rule once the household is ready.
 *
 * [household] and everything that needs Firestore are optional and run beside
 * captioning: if sign-in or Firestore is unavailable, captions still appear on screen.
 */
class KioskViewModel(
    private val engine: CaptionEngine,
    val gate: CaptureGate,
    private val sendPolicy: SendPolicy,
    private val changeCheck: CaptionChangeCheck,
    val motionActivity: MotionActivity,
    private val household: HouseholdSession? = null,
    private val uploader: CaptionUploader? = null,
    private val photoSource: PhotoSource? = null,
    private val lateWakeUp: LateWakeUpMonitor? = null,
    /** Registered faces (menu "Remember a face"); null when FACE_NAMES_ENABLED is off. */
    val faces: FaceController? = null,
    /** One-shot frame requests served by the camera analyzer before the caption gate. */
    val frameRequests: FrameRequests<Bitmap> = FrameRequests(),
    /** Shared on-device tier cooldown; cleared when the kiosk returns to the foreground. */
    private val tierCooldown: TierCooldown? = null,
    /** True while it is night by the clock; drives night and morning in Ano's room. Null: always day. */
    nightWindow: Flow<Boolean>? = null,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _state = MutableStateFlow(KioskUiState())
    val state: StateFlow<KioskUiState> = _state.asStateFlow()

    /** Family photos for the idle photo frame, newest first. Never camera frames. */
    private val _photos = MutableStateFlow<List<HomePhoto>>(emptyList())
    val photos: StateFlow<List<HomePhoto>> = _photos.asStateFlow()

    /** Ano's clip state machine for the room video; kept here so it survives rotation. */
    val ano: AnoDirector = AnoDirector()

    /** Ano writes while a note is written ([AutoWriting]); read and written on the main thread only. */
    private var autoWriting = AutoWriting()

    /** The fade through dark over the room (night and morning). */
    val roomFade: RoomFade = RoomFade()

    /** Night and morning in the room; runs on the main thread (viewModelScope), like the director. */
    private val roomNight = RoomNight(ano, roomFade, viewModelScope)

    init {
        household?.let { session ->
            viewModelScope.launch { session.run() }
            viewModelScope.launch {
                session.state.collect { householdState -> _state.update { it.withHousehold(householdState) } }
            }
            launchPerHousehold(session) { householdId -> listenToPhotos(householdId) }
            lateWakeUp?.let { monitor -> launchPerHousehold(session) { monitor.run(it) } }
        }
        nightWindow?.let { window -> viewModelScope.launch { roomNight.followWindow(window) } }
    }

    /** Debug only: night in the room now (until "Morning now" or the end of the next night window). */
    fun nightNow() {
        roomNight.night()
    }

    /** Debug only: morning in the room now. */
    fun morningNow() {
        roomNight.morning()
    }

    /**
     * The kiosk activity is in front again. AICore refuses on-device calls while the app
     * is in the background, so failures remembered then must not keep the on-device
     * models skipped (and captions on the cloud) now that it is back.
     */
    fun onAppForeground() {
        tierCooldown?.clear()
    }

    /** Debug only: caption the next camera frame, bypassing the send policy and throttle. */
    fun requestImmediateCapture() {
        gate.requestForced()
    }

    fun pairAnotherPhone() {
        household?.requestExtraPairing()
    }

    fun dismissExtraPairing() {
        household?.dismissExtraPairing()
    }

    fun onCameraError(error: Exception) {
        Log.w(TAG, "Camera could not start", error)
        _state.update { it.withError("Camera could not start.") }
    }

    /**
     * Called on the analysis thread after [gate] admitted a frame.
     * Takes ownership of [frame]: it is recycled as soon as captioning ends.
     * The gate stays in flight until the send decision is made.
     */
    fun onFrameCaptured(frame: Bitmap, reason: CaptureReason) {
        val capturedAtMillis = wallClock()
        _state.update { it.captioningStarted() }
        driveAno { it.onCaptioningStarted(ano.state.value.target) }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val entry = captionAndDiscard(frame, capturedAtMillis)
                _state.update { it.withCaption(entry) }
                val sent = decideAndSend(reason, entry)
                driveAno { it.onNoteFinished(ano.state.value.target, sent) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Caption failed ($reason)", e)
                _state.update { it.withError(describe(e)) }
                driveAno { it.onNoteFinished(ano.state.value.target, sent = false) }
            } finally {
                gate.finish()
            }
        }
    }

    private suspend fun captionAndDiscard(frame: Bitmap, capturedAtMillis: Long): CaptionEntry =
        try {
            engine.caption(frame).toEntry(newId(), capturedAtMillis)
        } finally {
            // Image discarded after captioning: the frame is freed here and was never
            // written to disk or kept anywhere. Only the sentence survives.
            frame.recycle()
        }

    /** Debug builds: shows the sample family message on the room card. */
    fun showSampleFamilyMessage() {
        _state.update { it.withFamilyMessage(SAMPLE_FAMILY_MESSAGE) }
    }

    /** Applies an [AutoWriting] step on the main thread (the director is not thread-safe). */
    private fun driveAno(step: (AutoWriting) -> Pair<AutoWriting, AnoPose?>) {
        viewModelScope.launch(Dispatchers.Main) {
            val (next, request) = step(autoWriting)
            autoWriting = next
            request?.let(ano::request)
        }
    }

    /** SAME captions stay on the kiosk screen but are not uploaded. Returns whether it was sent. */
    private suspend fun decideAndSend(reason: CaptureReason, entry: CaptionEntry): Boolean {
        val outcome = changeCheck.decide(reason, sendPolicy.lastSentText(), entry.text)
        Log.i(TAG, "Caption $reason -> $outcome")
        if (outcome.send) {
            sendPolicy.recordSent(entry.text)
            upload(entry)
            _state.update { it.withNoteSent(atMillis = wallClock(), source = entry.source) }
        }
        _state.update { it.withSendOutcome(reason, outcome) }
        return outcome.send
    }

    /**
     * Fire and forget: waits for the household, then writes the caption. Offline writes
     * are queued by Firestore. A failure is logged and shown; inference is never retried.
     */
    private fun upload(entry: CaptionEntry) {
        val session = household ?: return
        val captionUploader = uploader ?: return
        viewModelScope.launch {
            try {
                val householdId = session.state.mapNotNull { it.householdId }.first()
                captionUploader.upload(householdId, entry)
                _state.update { it.withUploadSucceeded() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Caption upload failed", e)
                _state.update { it.withUploadFailed(describe(e)) }
            }
        }
    }

    /** Runs [block] for the current household, restarting it if the household ever changes. */
    private fun launchPerHousehold(session: HouseholdSession, block: suspend (String) -> Unit) {
        viewModelScope.launch {
            session.state.mapNotNull { it.householdId }.distinctUntilChanged().collectLatest { block(it) }
        }
    }

    private suspend fun listenToPhotos(householdId: String) {
        val source = photoSource ?: return
        source.photos(householdId)
            .retryWhen { cause, _ ->
                Log.w(TAG, "Photo listener failed; retrying", cause)
                delay(PHOTO_RETRY_DELAY_MILLIS)
                true
            }
            .collect { _photos.value = it }
    }

    override fun onCleared() {
        faces?.close()
        super.onCleared()
    }

    private fun describe(error: Exception): String =
        listOfNotNull(error.javaClass.simpleName, error.message).joinToString(": ")
}
