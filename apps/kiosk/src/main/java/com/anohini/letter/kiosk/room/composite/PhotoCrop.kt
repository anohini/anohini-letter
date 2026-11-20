package com.anohini.letter.kiosk.room.composite

/** A part of a photo, in fractions of its width and height (origin top-left). */
data class CropRect(val left: Float, val top: Float, val width: Float, val height: Float)

private val WHOLE = CropRect(0f, 0f, 1f, 1f)

/**
 * The centred part of a [photoWidth] x [photoHeight] photo with the shape
 * [targetAspect] (width / height), as large as possible: the photo fills the print with
 * no bars. The whole photo when a size is unknown.
 */
fun centreCrop(photoWidth: Int, photoHeight: Int, targetAspect: Float): CropRect {
    if (photoWidth <= 0 || photoHeight <= 0 || targetAspect <= 0f) return WHOLE
    val photoAspect = photoWidth.toFloat() / photoHeight
    return if (photoAspect > targetAspect) {
        val width = targetAspect / photoAspect
        CropRect((1f - width) / 2f, 0f, width, 1f)
    } else {
        val height = photoAspect / targetAspect
        CropRect(0f, (1f - height) / 2f, 1f, height)
    }
}
