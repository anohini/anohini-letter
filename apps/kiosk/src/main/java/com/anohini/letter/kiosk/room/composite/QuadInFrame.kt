package com.anohini.letter.kiosk.room.composite

import com.anohini.letter.kiosk.room.ROOM_CLIP_WIDTH
import com.anohini.letter.kiosk.room.RoomVideoFrame

/** [quad] (clip pixels) where the clip is shown in [frame] (container units: px or dp). */
fun quadInFrame(quad: Quad, frame: RoomVideoFrame, clipWidth: Float = ROOM_CLIP_WIDTH): Quad {
    val scale = (frame.width / clipWidth).toDouble()
    fun shown(p: Point) = Point(frame.left + p.x * scale, frame.top + p.y * scale)
    return Quad(shown(quad.topLeft), shown(quad.topRight), shown(quad.bottomRight), shown(quad.bottomLeft))
}

/** The corners of [crop] in bitmap pixels, TL TR BR BL, as x, y pairs (for Matrix.setPolyToPoly). */
fun cropCorners(crop: CropRect, bitmapWidth: Int, bitmapHeight: Int): FloatArray {
    val left = crop.left * bitmapWidth
    val top = crop.top * bitmapHeight
    val right = (crop.left + crop.width) * bitmapWidth
    val bottom = (crop.top + crop.height) * bitmapHeight
    return floatArrayOf(left, top, right, top, right, bottom, left, bottom)
}

/** [quad]'s corners TL TR BR BL as x, y pairs. */
fun Quad.toFloats(): FloatArray = listOf(topLeft, topRight, bottomRight, bottomLeft)
    .flatMap { listOf(it.x.toFloat(), it.y.toFloat()) }
    .toFloatArray()
