package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.roundToInt

/** Long edge, in pixels, of the frame handed to the caption model. */
const val CAPTION_FRAME_LONG_EDGE = 768

data class FrameSize(val width: Int, val height: Int)

/** Target size that fits [maxLongEdge] while keeping aspect ratio. Never upscales. */
fun scaledFrameSize(width: Int, height: Int, maxLongEdge: Int): FrameSize {
    val longEdge = max(width, height)
    if (longEdge <= maxLongEdge) return FrameSize(width, height)
    val scale = maxLongEdge.toDouble() / longEdge
    return FrameSize(
        width = max(1, (width * scale).roundToInt()),
        height = max(1, (height * scale).roundToInt())
    )
}

/**
 * Returns a downscaled copy of [source], or [source] itself when it is already small enough.
 * The caller must recycle the returned bitmap if it is not the same instance as [source].
 */
fun downscaleForCaption(source: Bitmap, maxLongEdge: Int = CAPTION_FRAME_LONG_EDGE): Bitmap {
    val target = scaledFrameSize(source.width, source.height, maxLongEdge)
    if (target.width == source.width && target.height == source.height) return source
    return Bitmap.createScaledBitmap(source, target.width, target.height, true)
}
