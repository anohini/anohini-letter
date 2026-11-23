package com.anohini.letter.kiosk.room.composite

import kotlin.math.roundToInt

/** Photos at least this wide for their height (width / height) fill the landscape print, cropped. */
const val MATTED_BELOW_ASPECT = 1.2f

/** The photo on a mat fits in this share of the mat's height and width (the rest is mat). */
const val MAT_OPENING_FRACTION = 0.84f

/** Width of the cut edge of the mat around the photo, in pixels of the matted picture. */
const val MAT_BEVEL_PX = 3

/** The cut edge is the mat's colour this much darker. */
const val MAT_BEVEL_DARKEN = 0.08f

/** A mat thinner than this on any side is no mat: the photo keeps the crop. */
private const val MIN_MAT_MARGIN_PX = 2

/** A rectangle in whole pixels (right and bottom exclusive). */
data class IntRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * A photo shown whole on a mat: the matted picture is [width] x [height] (the print's
 * shape), the photo is scaled into [photo], and a [bevel] px darker line lies on the mat
 * just around it (the mat's cut edge).
 */
data class MatLayout(val width: Int, val height: Int, val photo: IntRect, val bevel: Int)

/**
 * How a [photoWidth] x [photoHeight] photo goes into a print of the shape [printAspect]
 * (width / height). Null when the photo keeps today's centre crop: landscape photos
 * ([MATTED_BELOW_ASPECT] and wider), unknown sizes or shapes, and photos too small for a
 * mat. Otherwise (portrait and square) the photo is shown whole, centred on a mat whose
 * long side is the photo's, at [MAT_OPENING_FRACTION] of the mat's height (or width, if
 * that is tighter).
 */
fun matLayout(photoWidth: Int, photoHeight: Int, printAspect: Float): MatLayout? {
    if (photoWidth <= 0 || photoHeight <= 0 || !printAspect.isFinite() || printAspect <= 0f) return null
    if (photoWidth.toFloat() / photoHeight >= MATTED_BELOW_ASPECT) return null
    val longSide = maxOf(photoWidth, photoHeight)
    val width = if (printAspect >= 1f) longSide else (longSide * printAspect).roundToInt()
    val height = if (printAspect >= 1f) (longSide / printAspect).roundToInt() else longSide
    val scale = minOf(
        MAT_OPENING_FRACTION.toDouble() * height / photoHeight,
        MAT_OPENING_FRACTION.toDouble() * width / photoWidth
    )
    val photoW = (photoWidth * scale).roundToInt()
    val photoH = (photoHeight * scale).roundToInt()
    val left = (width - photoW) / 2
    val top = (height - photoH) / 2
    val photo = IntRect(left, top, left + photoW, top + photoH)
    val margin = minOf(photo.left, photo.top, width - photo.right, height - photo.bottom)
    if (photoW <= 0 || photoH <= 0 || margin < MIN_MAT_MARGIN_PX) return null
    return MatLayout(width, height, photo, bevel = minOf(MAT_BEVEL_PX, margin / 2))
}

/** [argb] with its red, green and blue scaled down by [fraction] (0: unchanged, 1: black); alpha kept. */
fun darken(argb: Int, fraction: Float): Int {
    val keep = 1f - fraction.coerceIn(0f, 1f)
    fun channel(shift: Int): Int = (((argb shr shift) and 0xFF) * keep).roundToInt().coerceIn(0, 255) shl shift
    return (argb and 0xFF000000.toInt()) or channel(16) or channel(8) or channel(0)
}
