package com.anohini.letter.family.demo

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.anohini.letter.family.ui.Sketch
import com.anohini.letter.family.ui.drawSketch
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

private const val DEMO_JPEG_QUALITY = 85

/** Debug builds only: a sketch as a JPEG [pixelWidth] wide, so the demo's pictures go through the same decoding as real ones. */
internal fun sketchJpeg(sketch: Sketch, pixelWidth: Int): ByteArray {
    val height = (pixelWidth * sketch.height / sketch.width).roundToInt()
    val image = ImageBitmap(pixelWidth, height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(pixelWidth.toFloat(), height.toFloat())) {
        drawRect(Color.White)
        drawSketch(sketch)
    }
    return ByteArrayOutputStream().use { out ->
        image.asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, DEMO_JPEG_QUALITY, out)
        out.toByteArray()
    }
}
