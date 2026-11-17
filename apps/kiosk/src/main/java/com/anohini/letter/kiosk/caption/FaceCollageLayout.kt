package com.anohini.letter.kiosk.caption

import com.anohini.letter.kiosk.faces.MAX_FACES
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Share of the collage height taken by the reference-face strip. */
const val COLLAGE_STRIP_FRACTION = 0.28

/** Inner spacing of the strip, as a fraction of the strip height. */
private const val STRIP_PADDING_FRACTION = 0.06

/** Height of a name label, as a fraction of the strip height. */
private const val LABEL_HEIGHT_FRACTION = 0.24

data class LayoutBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** One reference face (square) and the name label directly underneath it. */
data class CollageTile(val face: LayoutBox, val label: LayoutBox)

data class CollageLayout(
    val width: Int,
    val height: Int,
    /** The camera frame, scaled, across the full width at the top. */
    val frame: LayoutBox,
    /** The reference strip below the frame. */
    val strip: LayoutBox,
    val tiles: List<CollageTile>
)

/**
 * Layout of the single image given to the on-device model: the camera frame on top and
 * a strip of [tileCount] labelled reference faces below, evenly spaced in equal cells.
 * The whole collage keeps the frame's aspect ratio, never upscales, and fits [maxLongEdge].
 */
fun faceCollageLayout(
    frameWidth: Int,
    frameHeight: Int,
    tileCount: Int,
    maxLongEdge: Int = CAPTION_FRAME_LONG_EDGE,
    stripFraction: Double = COLLAGE_STRIP_FRACTION
): CollageLayout {
    require(tileCount in 1..MAX_FACES) { "tileCount must be 1..$MAX_FACES" }
    require(frameWidth > 0 && frameHeight > 0) { "frame must not be empty" }
    val unscaledStrip = frameHeight * stripFraction / (1 - stripFraction)
    val scale = min(1.0, maxLongEdge / max(frameWidth.toDouble(), frameHeight + unscaledStrip))
    val width = max(1, (frameWidth * scale).roundToInt())
    val frameBottom = max(1, (frameHeight * scale).roundToInt())
    // Rounding must never push the total past the limit.
    val stripHeight = max(1, min((unscaledStrip * scale).roundToInt(), maxLongEdge - frameBottom))
    val height = frameBottom + stripHeight
    val strip = LayoutBox(0, frameBottom, width, height)
    return CollageLayout(
        width = width,
        height = height,
        frame = LayoutBox(0, 0, width, frameBottom),
        strip = strip,
        tiles = stripTiles(strip, tileCount)
    )
}

private fun stripTiles(strip: LayoutBox, count: Int): List<CollageTile> {
    val padding = max(1, (strip.height * STRIP_PADDING_FRACTION).roundToInt())
    val labelHeight = max(1, (strip.height * LABEL_HEIGHT_FRACTION).roundToInt())
    val cellWidth = strip.width / count
    val faceSide = max(1, min(strip.height - 2 * padding - labelHeight, cellWidth - 2 * padding))
    val blockTop = strip.top + (strip.height - faceSide - labelHeight) / 2
    return (0 until count).map { i ->
        val cellLeft = i * strip.width / count
        val cellRight = (i + 1) * strip.width / count
        val faceLeft = (cellLeft + cellRight - faceSide) / 2
        val face = LayoutBox(faceLeft, blockTop, faceLeft + faceSide, blockTop + faceSide)
        val label = LayoutBox(
            left = cellLeft + padding / 2,
            top = face.bottom,
            right = cellRight - padding / 2,
            bottom = face.bottom + labelHeight
        )
        CollageTile(face, label)
    }
}
