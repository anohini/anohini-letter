package com.anohini.letter.kiosk.motion

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.CaptureReason

private const val TAG = "MotionAnalyzer"

/** Width of the luma grid used for differencing (e.g. 640 px wide frames are sampled every 8 px). */
private const val LUMA_TARGET_WIDTH = 80

/** Frames are compared at most this often, so slow movement still adds up to a visible change. */
private const val SAMPLE_INTERVAL_MILLIS = 250L

/**
 * CameraX analyzer: non-AI motion detection on the Y plane.
 *
 * When motion passes the [gate] (or a heartbeat or debug capture is due), the frame is
 * converted to an upright Bitmap and handed to [onFrame], which takes ownership of it.
 * Every ImageProxy is closed. Runs on a single analysis thread.
 *
 * A pending [frameRequests] consumer gets the next frame (as an upright Bitmap it then
 * owns) before any motion or caption logic runs.
 *
 * [onFrameObserved] and [onMotion] report what the camera saw (for the late wake-up
 * rule) without coupling this class to any storage. [onLuma] gets the mean luma (0..255)
 * of every frame sampled for motion (the room's light, for night and morning): a number
 * only, never the picture.
 */
class MotionAnalyzer(
    private val gate: CaptureGate,
    private val onFrame: (Bitmap, CaptureReason) -> Unit,
    private val onFrameObserved: () -> Unit = {},
    private val onMotion: () -> Unit = {},
    private val onLuma: (Float) -> Unit = {},
    private val frameRequests: FrameRequests<Bitmap>? = null,
    private val detector: MotionDetector = MotionDetector(),
    private val clock: () -> Long = SystemClock::elapsedRealtime
) : ImageAnalysis.Analyzer {

    private var state = MotionState()
    private var lastSampleAtMillis: Long? = null

    override fun analyze(image: ImageProxy) {
        image.use { handle(it) }
    }

    private fun handle(image: ImageProxy) {
        // A requested frame (e.g. "Remember a face") is served first, outside the caption gate.
        frameRequests?.takePending()?.let { consumer ->
            deliverRequested(image, consumer)
            return
        }
        if (gate.isInFlight) {
            // Skip analysis while a caption is running; restart from a fresh reference afterwards.
            state = state.copy(previous = null)
            return
        }
        if (gate.tryBeginForced()) {
            deliver(image, CaptureReason.MANUAL)
            return
        }
        if (gate.tryBeginHeartbeat()) {
            deliver(image, CaptureReason.HEARTBEAT)
            return
        }
        val now = clock()
        val lastSample = lastSampleAtMillis
        if (lastSample != null && now - lastSample < SAMPLE_INTERVAL_MILLIS) return
        lastSampleAtMillis = now

        onFrameObserved()
        val luma = image.toLumaFrame()
        onLuma(luma.meanLuma())
        val decision = detector.evaluate(state, luma, now)
        state = decision.state
        if (!decision.motion) return
        onMotion()
        if (gate.tryBeginOnMotion()) deliver(image, CaptureReason.MOTION)
    }

    private fun deliverRequested(image: ImageProxy, consumer: (Bitmap) -> Unit) {
        val bitmap = try {
            image.toUprightBitmap()
        } catch (e: Exception) {
            Log.w(TAG, "Could not convert the requested camera frame", e)
            return
        }
        consumer(bitmap)
    }

    private fun deliver(image: ImageProxy, reason: CaptureReason) {
        val bitmap = try {
            image.toUprightBitmap()
        } catch (e: Exception) {
            Log.w(TAG, "Could not convert the camera frame", e)
            gate.finish()
            return
        }
        onFrame(bitmap, reason)
    }
}

private fun ImageProxy.toLumaFrame(): LumaFrame {
    val plane = planes[0]
    return downsampleLuma(
        buffer = plane.buffer,
        width = width,
        height = height,
        rowStride = plane.rowStride,
        pixelStride = plane.pixelStride,
        step = lumaStepFor(width, LUMA_TARGET_WIDTH)
    )
}

/** Converts the frame to a Bitmap rotated upright. Intermediate bitmaps are recycled. */
private fun ImageProxy.toUprightBitmap(): Bitmap {
    val raw = toBitmap()
    val degrees = imageInfo.rotationDegrees
    if (degrees == 0) return raw
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    if (rotated !== raw) raw.recycle()
    return rotated
}
