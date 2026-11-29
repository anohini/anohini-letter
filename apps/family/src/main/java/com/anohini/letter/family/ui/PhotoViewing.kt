package com.anohini.letter.family.ui

import com.anohini.letter.family.photos.SentPhoto
import kotlin.math.max
import kotlin.math.min

/** A pinch zooms the photo in the viewer up to this many times its fitted size. */
const val PHOTO_MAX_ZOOM = 4f

/** The photo the viewer shows: the one tapped ([photoId]) while the family still has it; null: TODAY. */
fun photoToView(photos: List<SentPhoto>, photoId: String?): SentPhoto? =
    photoId?.let { id -> photos.firstOrNull { it.id == id } }

/** A size in px. */
data class FittedSize(val width: Float, val height: Float)

/** A photo of [photoWidth] x [photoHeight] px fitted whole into a viewer of [viewWidth] x [viewHeight] px; the viewer's size without one. */
fun fittedSize(photoWidth: Int, photoHeight: Int, viewWidth: Float, viewHeight: Float): FittedSize {
    if (photoWidth <= 0 || photoHeight <= 0) return FittedSize(viewWidth, viewHeight)
    val scale = min(viewWidth / photoWidth, viewHeight / photoHeight)
    return FittedSize(photoWidth * scale, photoHeight * scale)
}

/**
 * How the photo in the viewer is zoomed: [scale] times its fitted size (1 to
 * [PHOTO_MAX_ZOOM]) about the viewer's middle, moved by [offsetX], [offsetY] (px), never
 * further than its edges reach past the viewer's, so a zoomed photo never shows a gap
 * where it could show more of itself.
 */
data class PhotoZoom(val scale: Float = 1f, val offsetX: Float = 0f, val offsetY: Float = 0f) {

    /** After a pinch by [zoom] and a pan by [panX], [panY] (px) of a photo [fitted] into a viewer of [viewWidth] x [viewHeight] px. */
    fun transformed(zoom: Float, panX: Float, panY: Float, fitted: FittedSize, viewWidth: Float, viewHeight: Float): PhotoZoom {
        val newScale = (scale * zoom).coerceIn(1f, PHOTO_MAX_ZOOM)
        val reachX = max(0f, (fitted.width * newScale - viewWidth) / 2f)
        val reachY = max(0f, (fitted.height * newScale - viewHeight) / 2f)
        return PhotoZoom(scale = newScale, offsetX = within(offsetX + panX, reachX), offsetY = within(offsetY + panY, reachY))
    }
}

/** [offset] kept within [-reach, reach]; exactly 0 (never -0) where the photo cannot move. */
private fun within(offset: Float, reach: Float): Float = if (reach > 0f) offset.coerceIn(-reach, reach) else 0f
