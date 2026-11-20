package com.anohini.letter.kiosk.ui

import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.room.RoomVideoFrame
import com.anohini.letter.kiosk.room.composite.Quad
import com.anohini.letter.kiosk.room.composite.centreCrop
import com.anohini.letter.kiosk.room.composite.cropCorners
import com.anohini.letter.kiosk.room.composite.quadInFrame
import com.anohini.letter.kiosk.room.composite.toFloats

/**
 * A still photo drawn into a picture area of the room that does not move (a frame on
 * the wall): [quad] in clip pixels, mapped with perspective onto where the clip shows
 * ([frame], in dp, as from [com.anohini.letter.kiosk.room.roomVideoFrame]). The photo is
 * centre-cropped to the quad's shape. Put it in the same container as the room video,
 * above it. Family photos are shown, never described, so it has no content description.
 */
@Composable
fun WallPhotoOverlay(photo: ImageBitmap, quad: Quad, frame: RoomVideoFrame, modifier: Modifier = Modifier) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    Canvas(modifier = modifier) {
        val pxFrame = RoomVideoFrame(frame.left.dp.toPx(), frame.top.dp.toPx(), frame.width.dp.toPx(), frame.height.dp.toPx())
        val target = quadInFrame(quad, pxFrame)
        val bitmap = photo.asAndroidBitmap()
        val crop = centreCrop(bitmap.width, bitmap.height, target.aspect.toFloat())
        val source = cropCorners(crop, bitmap.width, bitmap.height)
        val matrix = Matrix().apply { setPolyToPoly(source, 0, target.toFloats(), 0, 4) }
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val saved = native.save()
            native.concat(matrix)
            // Only the cropped part: it lands exactly on the quad.
            native.clipRect(source[0], source[1], source[4], source[5])
            native.drawBitmap(bitmap, 0f, 0f, paint)
            native.restoreToCount(saved)
        }
    }
}
