package com.anohini.letter.kiosk.photos

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Aspect ratios may differ by up to this share and still be center-cropped. 30% keeps
 * 9:16 phone photos full-bleed on a ~20:9 portrait phone (about 25% apart), while 3:4,
 * square and landscape photos are shown whole there. On a 16:10 tablet, photos of the
 * same orientation (4:3, 16:9) fill the screen and the other orientation is shown whole.
 */
private const val CROP_ASPECT_TOLERANCE = 0.30

/** How a family photo fills the frame. */
enum class PhotoFit {
    /** Close to the frame's shape: fill the frame and trim the edges. */
    CROP,

    /** A different shape (e.g. a landscape photo on a portrait screen): show it whole
     *  over a blurred, cropped copy of itself, so no heads are cut off. */
    FIT_WITH_BACKDROP
}

data class PixelSize(val width: Int, val height: Int)

/** Chooses [PhotoFit.CROP] only when photo and frame have nearly the same aspect ratio. */
fun photoFit(photoWidth: Int, photoHeight: Int, frameWidth: Int, frameHeight: Int): PhotoFit {
    if (photoWidth <= 0 || photoHeight <= 0 || frameWidth <= 0 || frameHeight <= 0) return PhotoFit.CROP
    val photoAspect = photoWidth.toDouble() / photoHeight
    val frameAspect = frameWidth.toDouble() / frameHeight
    val difference = max(photoAspect, frameAspect) / min(photoAspect, frameAspect) - 1
    return if (difference > CROP_ASPECT_TOLERANCE) PhotoFit.FIT_WITH_BACKDROP else PhotoFit.CROP
}

/**
 * The smallest size the photo must keep after decoding. Crop needs both edges to cover
 * the frame; fit only needs the size the whole photo is drawn at (the blurred backdrop
 * reuses the same bitmap, so it needs no extra detail).
 */
fun decodeTargetSize(
    photoWidth: Int,
    photoHeight: Int,
    frameWidth: Int,
    frameHeight: Int,
    fit: PhotoFit
): PixelSize {
    if (fit == PhotoFit.CROP || photoWidth <= 0 || photoHeight <= 0) return PixelSize(frameWidth, frameHeight)
    val scale = min(frameWidth.toDouble() / photoWidth, frameHeight.toDouble() / photoHeight)
    return PixelSize(
        width = max(1, (photoWidth * scale).roundToInt()),
        height = max(1, (photoHeight * scale).roundToInt())
    )
}
