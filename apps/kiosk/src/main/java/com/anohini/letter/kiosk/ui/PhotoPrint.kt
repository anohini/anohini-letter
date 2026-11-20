package com.anohini.letter.kiosk.ui

import kotlin.math.abs

/** The print is about this share of the note card's width. */
const val PRINT_WIDTH_FRACTION = 0.42f

/** Tilt range in degrees, either way: never quite straight, never askew. */
const val PRINT_MIN_TILT = 2f
const val PRINT_MAX_TILT = 6f

/** The picture is cropped into this range of shapes (width / height), like a real print. */
const val PRINT_MIN_ASPECT = 3f / 4f
const val PRINT_MAX_ASPECT = 4f / 3f

/** Below this height (dp) a print would be a speck; none is shown. */
const val PRINT_MIN_HEIGHT = 56f

private const val TILT_STEPS = 400

/**
 * A few degrees of tilt, stable for [photoId] (String.hashCode is specified, so the same
 * photo always lands the same way), between [PRINT_MIN_TILT] and [PRINT_MAX_TILT] either way.
 */
fun printTiltDegrees(photoId: String): Float {
    val hash = photoId.hashCode()
    val step = abs(hash % (TILT_STEPS + 1))
    val magnitude = PRINT_MIN_TILT + (PRINT_MAX_TILT - PRINT_MIN_TILT) * step / TILT_STEPS
    return if (hash and 1 == 0) magnitude else -magnitude
}

/** Shape of the picture area for a photo of [width] x [height]; square when unknown. */
fun printPictureAspect(width: Int, height: Int): Float =
    if (width <= 0 || height <= 0) 1f else (width.toFloat() / height).coerceIn(PRINT_MIN_ASPECT, PRINT_MAX_ASPECT)

/** Outer size of a print (picture and its white [border] on every side), in dp. */
data class PrintSize(val width: Float, val height: Float)

/**
 * [PRINT_WIDTH_FRACTION] of [cardWidth], with the picture at [pictureAspect]; when that is
 * taller than [maxHeight] (the wall left above Ano), the print shrinks to fit. Null when
 * it would be smaller than [PRINT_MIN_HEIGHT].
 */
fun printSize(cardWidth: Float, pictureAspect: Float, border: Float, maxHeight: Float): PrintSize? {
    val width = cardWidth * PRINT_WIDTH_FRACTION
    val height = (width - 2 * border) / pictureAspect + 2 * border
    val size = if (height <= maxHeight) {
        PrintSize(width, height)
    } else {
        PrintSize((maxHeight - 2 * border) * pictureAspect + 2 * border, maxHeight)
    }
    return size.takeIf { it.height >= PRINT_MIN_HEIGHT }
}
