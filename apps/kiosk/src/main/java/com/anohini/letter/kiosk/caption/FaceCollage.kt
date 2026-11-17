package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface

/**
 * Light strip and label backgrounds with dark, bold names, legible to the model's OCR.
 * Brand values (AnohiniColors WarmIvory and DeepIndigo); labels are plain white.
 */
private val STRIP_COLOR = Color.rgb(0xEF, 0xEA, 0xEA)
private val LABEL_COLOR = Color.WHITE
private val NAME_COLOR = Color.rgb(0x3E, 0x3C, 0x52)
private val DIVIDER_COLOR = NAME_COLOR

/** Name text height relative to its label, and the smallest size it may shrink to. */
private const val NAME_TEXT_FRACTION = 0.72f
private const val MIN_NAME_TEXT_PX = 10f
private const val DIVIDER_PX = 3

/**
 * Builds the single on-device caption image: [frame] scaled on top, [faces] as labelled
 * tiles in a strip below (see [faceCollageLayout]). Draws straight from the sources into
 * one new bitmap, so there are no intermediate bitmaps. The caller recycles the result
 * and still owns [frame] and every face bitmap.
 */
fun buildFaceCollage(
    frame: Bitmap,
    faces: List<ReferenceFace>,
    maxLongEdge: Int = CAPTION_FRAME_LONG_EDGE
): Bitmap {
    val layout = faceCollageLayout(frame.width, frame.height, faces.size, maxLongEdge)
    val collage = Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(collage)
    val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(frame, null, layout.frame.toRect(), imagePaint)
    canvas.drawRect(layout.strip.toRect(), fill(STRIP_COLOR))
    val divider = Rect(0, layout.strip.top, layout.width, layout.strip.top + DIVIDER_PX)
    canvas.drawRect(divider, fill(DIVIDER_COLOR))
    faces.zip(layout.tiles).forEach { (face, tile) ->
        canvas.drawBitmap(face.image, null, tile.face.toRect(), imagePaint)
        canvas.drawRect(tile.label.toRect(), fill(LABEL_COLOR))
        drawName(canvas, face.name, tile.label)
    }
    return collage
}

/** Centred, as large as the label allows; shrinks long names to fit the label width. */
private fun drawName(canvas: Canvas, name: String, label: LayoutBox) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = NAME_COLOR
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        textSize = label.height * NAME_TEXT_FRACTION
    }
    val available = label.width * 0.94f
    val measured = paint.measureText(name)
    if (measured > available) {
        paint.textSize = (paint.textSize * available / measured).coerceAtLeast(MIN_NAME_TEXT_PX)
    }
    val metrics = paint.fontMetrics
    val baseline = (label.top + label.bottom) / 2f - (metrics.ascent + metrics.descent) / 2f
    canvas.drawText(name, (label.left + label.right) / 2f, baseline, paint)
}

private fun fill(color: Int) = Paint().apply {
    this.color = color
    style = Paint.Style.FILL
}

private fun LayoutBox.toRect() = Rect(left, top, right, bottom)
