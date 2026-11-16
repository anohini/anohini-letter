package com.anohini.letter.family.photos

import kotlin.math.max
import kotlin.math.roundToInt

/** Long edge of a photo sent to the home frame. */
const val MAX_PHOTO_EDGE_PX = 1280

/** 700 KB. Must match the `jpeg.size()` limit in `firebase/firestore.rules`. */
const val MAX_PHOTO_BYTES = 700 * 1024

const val START_JPEG_QUALITY = 85
const val MIN_JPEG_QUALITY = 45
const val JPEG_QUALITY_STEP = 10

data class PixelSize(val width: Int, val height: Int)

/** Scales [width] x [height] down so the long edge is at most [maxEdge]; never up. */
fun targetSize(width: Int, height: Int, maxEdge: Int = MAX_PHOTO_EDGE_PX): PixelSize {
    require(width > 0 && height > 0) { "Photo dimensions must be positive." }
    val longEdge = max(width, height)
    if (longEdge <= maxEdge) return PixelSize(width, height)
    val scale = maxEdge.toDouble() / longEdge
    fun scaled(edge: Int): Int =
        if (edge == longEdge) maxEdge else (edge * scale).roundToInt().coerceIn(1, maxEdge)
    return PixelSize(scaled(width), scaled(height))
}

/**
 * Power-of-two decode sample size: the largest that still decodes at least
 * [maxEdge] px on the long edge, so the final scale step only shrinks.
 */
fun inSampleSizeFor(width: Int, height: Int, maxEdge: Int = MAX_PHOTO_EDGE_PX): Int {
    val longEdge = max(width, height)
    return generateSequence(1) { it * 2 }
        .takeWhile { sample -> longEdge / sample >= maxEdge }
        .lastOrNull() ?: 1
}

/** JPEG qualities to try, best first: 85, 75, ... down to [floor]. */
fun qualityLadder(
    start: Int = START_JPEG_QUALITY,
    floor: Int = MIN_JPEG_QUALITY,
    step: Int = JPEG_QUALITY_STEP
): List<Int> = generateSequence(start) { it - step }.takeWhile { it >= floor }.toList()

/** A JPEG that fits the byte limit, and the quality that produced it. */
class JpegFit(val bytes: ByteArray, val quality: Int)

/**
 * Encodes at each quality in order and returns the first result within
 * [limitBytes]; lower qualities are not tried once one fits. Null if none fits.
 */
fun firstJpegWithinLimit(
    qualities: List<Int>,
    limitBytes: Int = MAX_PHOTO_BYTES,
    encode: (quality: Int) -> ByteArray
): JpegFit? =
    qualities.asSequence()
        .map { quality -> JpegFit(encode(quality), quality) }
        .firstOrNull { it.bytes.size <= limitBytes }

/** How to turn decoded pixels upright: rotate clockwise, then mirror horizontally. */
data class OrientationFix(val rotationDegrees: Int, val mirror: Boolean) {
    fun apply(size: PixelSize): PixelSize =
        if (rotationDegrees % 180 == 0) size else PixelSize(size.height, size.width)
}

/**
 * Maps an EXIF orientation tag (1-8) to the fix. Re-encoding drops EXIF, so the
 * orientation must be baked into the pixels. Unknown values mean "as is".
 */
fun orientationFix(exifOrientation: Int): OrientationFix = when (exifOrientation) {
    2 -> OrientationFix(0, true)
    3 -> OrientationFix(180, false)
    4 -> OrientationFix(180, true)
    5 -> OrientationFix(90, true)
    6 -> OrientationFix(90, false)
    7 -> OrientationFix(270, true)
    8 -> OrientationFix(270, false)
    else -> OrientationFix(0, false)
}
