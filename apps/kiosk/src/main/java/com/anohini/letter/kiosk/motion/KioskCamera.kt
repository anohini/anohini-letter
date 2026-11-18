package com.anohini.letter.kiosk.motion

import android.content.Context
import android.util.Size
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
 * CameraX sizes are in sensor orientation, so this stays landscape on the portrait
 * kiosk: frames arrive sideways and are turned upright with imageInfo.rotationDegrees,
 * which CameraX derives from the display rotation when the use case is bound.
 */
private val ANALYSIS_SIZE = Size(640, 480)

/**
 * Binds a front-camera ImageAnalysis use case to a lifecycle.
 * No Preview use case: the terminal is a photo frame, not a camera.
 */
class KioskCamera(private val context: Context) {

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    fun start(
        owner: LifecycleOwner,
        analyzer: ImageAnalysis.Analyzer,
        onError: (Exception) -> Unit
    ) {
        owner.lifecycleScope.launch {
            try {
                val provider = ProcessCameraProvider.getInstance(context).await()
                provider.unbindAll()
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, buildAnalysis(analyzer))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    fun shutdown() {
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
            .build()
            .also { it.setAnalyzer(analysisExecutor, analyzer) }
    }
}
