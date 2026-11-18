package com.anohini.letter.kiosk.motion

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Display
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Low resolution is enough for motion; the caption frame is downscaled to 768 px anyway.
 * CameraX sizes are in sensor orientation, so frames may arrive sideways; they are
 * turned upright with imageInfo.rotationDegrees, which CameraX derives from the use
 * case's target rotation (the display rotation, see [KioskCamera]).
 */
private val ANALYSIS_SIZE = Size(640, 480)

/**
 * Binds a front-camera ImageAnalysis use case to a lifecycle.
 * No Preview use case: the terminal is a photo frame, not a camera.
 *
 * The kiosk follows the device orientation. A 90-degree turn recreates the activity,
 * which binds a fresh use case at the new display rotation. A 180-degree turn (e.g.
 * landscape to reverse landscape) does not recreate the activity, so a display listener
 * keeps the target rotation in step and captioned frames stay upright.
 */
class KioskCamera(private val context: Context) {

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val displayManager: DisplayManager? = context.getSystemService(DisplayManager::class.java)
    private var rotationListener: DisplayManager.DisplayListener? = null

    fun start(
        owner: LifecycleOwner,
        analyzer: ImageAnalysis.Analyzer,
        onError: (Exception) -> Unit
    ) {
        owner.lifecycleScope.launch {
            try {
                val provider = ProcessCameraProvider.getInstance(context).await()
                provider.unbindAll()
                val analysis = buildAnalysis(analyzer)
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
                followDisplayRotation(analysis)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    fun shutdown() {
        stopFollowingRotation()
        analysisExecutor.shutdown()
    }

    private fun buildAnalysis(analyzer: ImageAnalysis.Analyzer): ImageAnalysis {
        val resolution = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(ANALYSIS_SIZE, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
            )
            .build()
        return ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(resolution)
            .setTargetRotation(displayRotation())
            .build()
            .also { it.setAnalyzer(analysisExecutor, analyzer) }
    }

    /** Replaces any earlier listener, so a repeated start never leaks one. */
    private fun followDisplayRotation(analysis: ImageAnalysis) {
        stopFollowingRotation()
        val manager = displayManager ?: return
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) analysis.targetRotation = displayRotation()
            }

            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit
        }
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        rotationListener = listener
    }

    private fun stopFollowingRotation() {
        rotationListener?.let { displayManager?.unregisterDisplayListener(it) }
        rotationListener = null
    }

    /** The kiosk runs on the built-in screen. */
    private fun displayRotation(): Int =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
}
