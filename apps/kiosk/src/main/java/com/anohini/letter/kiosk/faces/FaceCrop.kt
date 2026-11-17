package com.anohini.letter.kiosk.faces

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Margin added on each side of the detected face box, as a fraction of its long side. */
const val FACE_CROP_MARGIN = 0.3

/** Edge length, in pixels, of a stored reference face. */
const val FACE_TILE_SIZE = 256

/** A detected face's bounding box in image pixels; may extend past the image edges. */
data class FaceBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

data class SquareCrop(val left: Int, val top: Int, val size: Int)

/**
 * A square around [face] with [margin] on every side, shifted (and if needed shrunk)
 * to lie fully inside the image. Null for an empty box or image.
 */
fun faceSquareCrop(face: FaceBox, imageWidth: Int, imageHeight: Int, margin: Double = FACE_CROP_MARGIN): SquareCrop? {
    val faceWidth = face.right - face.left
    val faceHeight = face.bottom - face.top
    if (faceWidth <= 0 || faceHeight <= 0 || imageWidth <= 0 || imageHeight <= 0) return null
    val wanted = (max(faceWidth, faceHeight) * (1 + 2 * margin)).roundToInt()
    val size = min(wanted, min(imageWidth, imageHeight))
    val centreX = (face.left + face.right) / 2
    val centreY = (face.top + face.bottom) / 2
    return SquareCrop(
        left = (centreX - size / 2).coerceIn(0, imageWidth - size),
        top = (centreY - size / 2).coerceIn(0, imageHeight - size),
        size = size
    )
}

/** The largest centred square; used for sample images that are already face crops. */
fun centreSquareCrop(width: Int, height: Int): SquareCrop {
    val size = min(width, height)
    return SquareCrop(left = (width - size) / 2, top = (height - size) / 2, size = size)
}

fun isRoughlySquare(width: Int, height: Int, tolerance: Double = 0.1): Boolean {
    val longSide = max(width, height)
    return longSide > 0 && abs(width - height) <= longSide * tolerance
}
