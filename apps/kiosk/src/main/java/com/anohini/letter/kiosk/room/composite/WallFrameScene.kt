package com.anohini.letter.kiosk.room.composite

import android.graphics.Bitmap
import com.anohini.letter.kiosk.room.ROOM_CLIP_HEIGHT
import com.anohini.letter.kiosk.room.ROOM_CLIP_WIDTH

/** Wall matte: a colour distance (RGB, 0..1) to the wall plate up to [low] is bare wall; beyond [high], something in front. */
data class WallMatch(val low: Float = 0.06f, val high: Float = 0.14f) {
    init {
        require(low in 0f..high) { "Wall match thresholds must satisfy 0 <= low <= high" }
    }
}

/**
 * One lighting of the hung frame: the overlay image (frame, mat, shadow; transparent
 * picture), the clean wall plate under it (no frame, nail included), and the colour the
 * photo is multiplied by (1 by day; the night wall's colour ratio at night).
 */
class WallFrameVariant(val frame: Bitmap, val wall: Bitmap, val photoTint: FloatArray)

/**
 * What [WallFrameEffect] draws over the clips without the frame: the [day] or [night]
 * variant (by clip) into [geometry]'s box, with the photo of the hung frame, only where
 * the video still matches the variant's wall ([match]), so Ano passes in front of it.
 * [frames] says per video frame whether a photo hangs (no photo: nothing is drawn, the
 * nail shows) and whether the clip is a night clip.
 */
class WallFrameScene(
    val day: WallFrameVariant,
    val night: WallFrameVariant,
    val geometry: WallFrameGeometry,
    val frames: RoomFrames,
    val match: WallMatch = WallMatch(),
    val videoWidth: Float = ROOM_CLIP_WIDTH,
    val videoHeight: Float = ROOM_CLIP_HEIGHT
)

/**
 * The mean colour ratio [lit] / [reference] (ARGB pixels of the same size, [width] wide)
 * over [area] (pixels of those images): the tint that gives a photo the lighting of [lit].
 */
fun meanColourRatio(lit: IntArray, reference: IntArray, width: Int, area: PixelRect): FloatArray {
    require(lit.size == reference.size) { "The two images must have the same size" }
    val sums = DoubleArray(3)
    var count = 0
    for (y in area.top.toInt() until area.bottom.toInt()) {
        for (x in area.left.toInt() until area.right.toInt()) {
            val i = y * width + x
            if (i !in lit.indices) continue
            for (c in 0 until 3) {
                val shift = 16 - 8 * c
                val l = (lit[i] shr shift) and 0xFF
                val r = ((reference[i] shr shift) and 0xFF).coerceAtLeast(1)
                sums[c] += l.toDouble() / r
            }
            count++
        }
    }
    if (count == 0) return floatArrayOf(1f, 1f, 1f)
    return FloatArray(3) { (sums[it] / count).toFloat().coerceIn(0f, 1f) }
}
