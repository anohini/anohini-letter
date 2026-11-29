package com.anohini.letter.kiosk.motion

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.Size
import android.view.Display
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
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

private const val TAG = "KioskCamera"

/**
 * Low resolution is enough for motion; the caption frame is downscaled to 768 px anyway.
 * CameraX sizes are in sensor orientation, so frames may arrive sideways; they are
 * turned upright with imageInfo.rotationDegrees, which CameraX derives from the use
 * case's target rotation (the display rotation, see [KioskCamera]).
 */
private val ANALYSIS_SIZE = Size(640, 480)

/**
 * Enough for the live picture (about 300 dp wide), in the same 4:3 as the analysis, so
 * the picture shows what "Take photo" sees.
 */
private val PREVIEW_SIZE = Size(1280, 960)

/** The analysis is bound to [owner] through [provider]; a live picture binds beside it. */
private data class BoundCamera(val provider: ProcessCameraProvider, val owner: LifecycleOwner)

/**
 * Binds a front-camera ImageAnalysis use case to a lifecycle. A Preview use case is bound
 * beside it only while "Add a person" shows the live picture ([LivePreview]), and unbound
 * when that closes: the terminal is a photo frame, not a camera.
 *
 * The kiosk follows the device orientation. A 90-degree turn recreates the activity,
 * which binds a fresh use case at the new display rotation. A 180-degree turn (e.g.
 * landscape to reverse landscape) does not recreate the activity, so a display listener
 * keeps the target rotation in step and captioned frames stay upright.
 *
 * All calls are on the main thread.
 */
class KioskCamera(private val context: Context) : LivePreview {

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val displayManager: DisplayManager? = context.getSystemService(DisplayManager::class.java)
    private var rotationListener: DisplayManager.DisplayListener? = null
    private var bound: BoundCamera? = null

    /** Where the open "Add a person" dialog wants the live picture, if it is open. */
    private var previewSurface: Preview.SurfaceProvider? = null
    private var preview: Preview? = null

    fun start(
        owner: LifecycleOwner,
        analyzer: ImageAnalysis.Analyzer,
        onError: (Exception) -> Unit
    ) {
        owner.lifecycleScope.launch {
            try {
                val provider = ProcessCameraProvider.getInstance(context).await()
                provider.unbindAll()
                preview = null
                val analysis = buildAnalysis(analyzer)
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
                bound = BoundCamera(provider, owner)
                followDisplayRotation(analysis)
                // A dialog opened before the camera was ready gets its picture now.
                bindPreview()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    override fun show(surface: Preview.SurfaceProvider) {
        previewSurface = surface
        bindPreview()
    }

    override fun hide(surface: Preview.SurfaceProvider) {
        if (previewSurface !== surface) return
        previewSurface = null
        unbindPreview()
    }

    fun shutdown() {
        stopFollowingRotation()
        previewSurface = null
        unbindPreview()
        bound = null
        analysisExecutor.shutdown()
    }

    /** Draws into the wanted surface once the camera runs; binds the Preview the first time. */
    private fun bindPreview() {
        val camera = bound ?: return
        val surface = previewSurface ?: return
        val shown = preview ?: bindNewPreview(camera) ?: return
        shown.setSurfaceProvider(surface)
    }

    private fun bindNewPreview(camera: BoundCamera): Preview? = try {
        buildPreview().also { built ->
            camera.provider.bindToLifecycle(camera.owner, CameraSelector.DEFAULT_FRONT_CAMERA, built)
            preview = built
        }
    } catch (e: RuntimeException) {
        // An unsupported use case combination (IllegalArgumentException) or a finished
        // lifecycle (IllegalStateException): the dialog keeps its empty frame, motion runs on.
        Log.w(TAG, "The live picture could not be shown", e)
        null
    }

    /** Only the Preview goes; the motion analysis stays bound. */
    private fun unbindPreview() {
        val shown = preview ?: return
        preview = null
        bound?.provider?.unbind(shown)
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

    private fun buildPreview(): Preview {
        val resolution = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(PREVIEW_SIZE, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
            )
            .build()
        return Preview.Builder()
            .setResolutionSelector(resolution)
            .setTargetRotation(displayRotation())
            .build()
    }

    /** Replaces any earlier listener, so a repeated start never leaks one. */
    private fun followDisplayRotation(analysis: ImageAnalysis) {
        stopFollowingRotation()
        val manager = displayManager ?: return
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(displayId: Int) {
                if (displayId != Display.DEFAULT_DISPLAY) return
                val rotation = displayRotation()
                analysis.targetRotation = rotation
                preview?.targetRotation = rotation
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
