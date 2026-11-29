package com.anohini.letter.kiosk.room.frame

import kotlin.math.max
import kotlin.math.min

/** A photo shown large zooms from 1x (fitted whole, as it opens) up to 4x (owner, 2026-11-29). */
const val PHOTO_ZOOM_MIN = 1f
const val PHOTO_ZOOM_MAX = 4f

/** A double tap at 1x zooms to this, around the tapped point; zoomed in, it goes back to 1x. */
const val PHOTO_ZOOM_DOUBLE_TAP = 2.5f

/** A pinch that ends this close to 1x counts as 1x (a double tap then zooms in). */
private const val ZOOMED_IN_MARGIN = 0.01f

/**
 * Where a photo shown large zooms: its area on screen ([viewportWidth] x [viewportHeight] px)
 * and the photo's size fitted whole in it at 1x ([photoWidth] x [photoHeight] px, centred).
 */
data class ZoomViewport(val viewportWidth: Float, val viewportHeight: Float, val photoWidth: Float, val photoHeight: Float) {

    /** How far the photo's centre may move from the area's centre across, at [scale], with no empty space past its edges. */
    fun maxOffsetX(scale: Float): Float = max(0f, (photoWidth * scale - viewportWidth) / 2f)

    /** The same, up or down. */
    fun maxOffsetY(scale: Float): Float = max(0f, (photoHeight * scale - viewportHeight) / 2f)

    companion object {
        /** An image of [imageWidth] x [imageHeight] fitted whole in the area, as ContentScale.Fit draws it; no photo while it has no size. */
        fun fitting(viewportWidth: Float, viewportHeight: Float, imageWidth: Float, imageHeight: Float): ZoomViewport {
            if (imageWidth <= 0f || imageHeight <= 0f) return ZoomViewport(viewportWidth, viewportHeight, 0f, 0f)
            val fit = min(viewportWidth / imageWidth, viewportHeight / imageHeight)
            return ZoomViewport(viewportWidth, viewportHeight, imageWidth * fit, imageHeight * fit)
        }
    }
}

/**
 * How a photo shown large is zoomed: [scale] times its fitted size ([PHOTO_ZOOM_MIN] to
 * [PHOTO_ZOOM_MAX]), its centre moved ([offsetX], [offsetY]) px from the centre of its area
 * ([ZoomViewport]). Every change keeps it within the photo's edges ([within]): where the
 * zoomed photo is wider (or taller) than its area, its edges never come inside the area;
 * where it is not, it stays centred. At 1x it is whole and centred, as it opens.
 */
data class PhotoZoom(val scale: Float = PHOTO_ZOOM_MIN, val offsetX: Float = 0f, val offsetY: Float = 0f) {

    val isZoomedIn: Boolean get() = scale > PHOTO_ZOOM_MIN + ZOOMED_IN_MARGIN

    /**
     * A pinch or a drag (one step of it): the fingers' centre is now at ([centroidX],
     * [centroidY]) px in the area, having moved by ([panX], [panY]), and their spread changed
     * by [zoomChange]. The point of the photo that was under the fingers stays under them.
     */
    fun transformed(viewport: ZoomViewport, centroidX: Float, centroidY: Float, panX: Float, panY: Float, zoomChange: Float): PhotoZoom {
        val newScale = (scale * zoomChange).coerceIn(PHOTO_ZOOM_MIN, PHOTO_ZOOM_MAX)
        return zoomedAround(viewport, centroidX - panX, centroidY - panY, newScale)
            .moved(panX, panY)
            .within(viewport)
    }

    /** A double tap at ([x], [y]) px in the area: zoomed in, back to 1x; else [PHOTO_ZOOM_DOUBLE_TAP] around that point. */
    fun doubleTapped(viewport: ZoomViewport, x: Float, y: Float): PhotoZoom =
        if (isZoomedIn) PhotoZoom() else zoomedAround(viewport, x, y, PHOTO_ZOOM_DOUBLE_TAP).within(viewport)

    /** [fraction] (0 to 1) of the way to [target], within the photo's edges at every step (the double tap's animation). */
    fun towards(target: PhotoZoom, fraction: Float, viewport: ZoomViewport): PhotoZoom =
        PhotoZoom(
            scale = lerp(scale, target.scale, fraction),
            offsetX = lerp(offsetX, target.offsetX, fraction),
            offsetY = lerp(offsetY, target.offsetY, fraction)
        ).within(viewport)

    /** Within 1x to 4x and the photo's edges in [viewport] (also once the area or the photo changes size). */
    fun within(viewport: ZoomViewport): PhotoZoom {
        val shownScale = scale.coerceIn(PHOTO_ZOOM_MIN, PHOTO_ZOOM_MAX)
        val maxX = viewport.maxOffsetX(shownScale)
        val maxY = viewport.maxOffsetY(shownScale)
        return PhotoZoom(shownScale, offsetX.coerceIn(-maxX, maxX), offsetY.coerceIn(-maxY, maxY))
    }

    /** Zoomed to [newScale] with the photo's point under ([x], [y]) px in the area kept there. */
    private fun zoomedAround(viewport: ZoomViewport, x: Float, y: Float, newScale: Float): PhotoZoom {
        val fromCentreX = x - viewport.viewportWidth / 2f
        val fromCentreY = y - viewport.viewportHeight / 2f
        val ratio = newScale / scale
        return PhotoZoom(
            scale = newScale,
            offsetX = fromCentreX - ratio * (fromCentreX - offsetX),
            offsetY = fromCentreY - ratio * (fromCentreY - offsetY)
        )
    }

    private fun moved(panX: Float, panY: Float): PhotoZoom = copy(offsetX = offsetX + panX, offsetY = offsetY + panY)
}

private fun lerp(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction
