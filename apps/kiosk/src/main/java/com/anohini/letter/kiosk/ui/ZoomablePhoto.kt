package com.anohini.letter.kiosk.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.anohini.letter.kiosk.room.frame.PhotoZoom
import com.anohini.letter.kiosk.room.frame.ZoomViewport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A double tap zooms in or back out over this long. */
private const val DOUBLE_TAP_ZOOM_MILLIS = 250

/**
 * [bitmap] fitted whole in this area at 1x, which two fingers zoom ([PhotoZoom]: 1x to 4x
 * around the fingers, panned while zoomed in, never past the photo's edges) and a double tap
 * zooms to 2.5x around the tapped point or back to 1x (animated). Clipped to its area, so a
 * zoomed photo never covers what is around it. A single tap does nothing. [colorFilter]
 * veils the photo's own pixels (at night).
 */
@Composable
internal fun ZoomablePhoto(bitmap: ImageBitmap, colorFilter: ColorFilter?, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    // A new photo starts whole, in new nodes, so its area is measured for it.
    key(bitmap) {
        val zoom = remember { PhotoZoomState(bitmap.width, bitmap.height, scope) }
        Box(
            modifier = modifier
                .clipToBounds()
                .onSizeChanged(zoom::resize)
                .pointerInput(zoom) { detectTapGestures(onDoubleTap = zoom::doubleTap) }
                .pointerInput(zoom) {
                    detectTransformGestures { centroid, pan, zoomChange, _ -> zoom.transform(centroid, pan, zoomChange) }
                }
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                // Read in the layer only: a pinch redraws the photo without recomposing anything.
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val shown = zoom.zoom
                        scaleX = shown.scale
                        scaleY = shown.scale
                        translationX = shown.offsetX
                        translationY = shown.offsetY
                    }
            )
        }
    }
}

/** The zoom of one photo of [imageWidth] x [imageHeight] px in its area; a double tap animates on [scope]. */
@Stable
private class PhotoZoomState(private val imageWidth: Int, private val imageHeight: Int, private val scope: CoroutineScope) {
    var zoom by mutableStateOf(PhotoZoom())
        private set

    private var viewport = ZoomViewport(viewportWidth = 0f, viewportHeight = 0f, photoWidth = 0f, photoHeight = 0f)
    private var doubleTapAnimation: Job? = null

    fun resize(size: IntSize) {
        viewport = ZoomViewport.fitting(size.width.toFloat(), size.height.toFloat(), imageWidth.toFloat(), imageHeight.toFloat())
        zoom = zoom.within(viewport)
    }

    /** One step of a pinch or a drag; it stops a double tap's animation where it is. */
    fun transform(centroid: Offset, pan: Offset, zoomChange: Float) {
        doubleTapAnimation?.cancel()
        zoom = zoom.transformed(viewport, centroid.x, centroid.y, pan.x, pan.y, zoomChange)
    }

    fun doubleTap(at: Offset) {
        doubleTapAnimation?.cancel()
        val from = zoom
        val target = from.doubleTapped(viewport, at.x, at.y)
        doubleTapAnimation = scope.launch {
            animate(initialValue = 0f, targetValue = 1f, animationSpec = tween(DOUBLE_TAP_ZOOM_MILLIS)) { fraction, _ ->
                zoom = from.towards(target, fraction, viewport)
            }
        }
    }
}
