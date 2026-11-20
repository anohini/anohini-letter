package com.anohini.letter.kiosk.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

private const val PATTERN_WIDTH = 1200
private const val PATTERN_HEIGHT = 900
private const val GRID_STEP = 100

/**
 * A plain test picture for the photo composite (never a family photo, so screenshots are
 * safe): four coloured quadrants, a grid, a centre ring and "TL" in the top-left corner,
 * so position, orientation and crop are easy to read. Landscape 4:3; the portrait print
 * shows its centre 3:4.
 */
internal fun testPattern(): Bitmap {
    val bitmap = Bitmap.createBitmap(PATTERN_WIDTH, PATTERN_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val halfW = PATTERN_WIDTH / 2f
    val halfH = PATTERN_HEIGHT / 2f
    listOf(
        Triple(0f, 0f, Color.rgb(214, 96, 77)),
        Triple(halfW, 0f, Color.rgb(84, 140, 196)),
        Triple(0f, halfH, Color.rgb(98, 170, 110)),
        Triple(halfW, halfH, Color.rgb(232, 190, 80))
    ).forEach { (left, top, color) ->
        paint.color = color
        canvas.drawRect(left, top, left + halfW, top + halfH, paint)
    }
    paint.color = Color.WHITE
    paint.strokeWidth = 4f
    for (x in 0..PATTERN_WIDTH step GRID_STEP) canvas.drawLine(x.toFloat(), 0f, x.toFloat(), PATTERN_HEIGHT.toFloat(), paint)
    for (y in 0..PATTERN_HEIGHT step GRID_STEP) canvas.drawLine(0f, y.toFloat(), PATTERN_WIDTH.toFloat(), y.toFloat(), paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 16f
    canvas.drawCircle(halfW, halfH, 220f, paint)
    paint.style = Paint.Style.FILL
    paint.color = Color.BLACK
    paint.textSize = 160f
    canvas.drawText("TL", 40f, 180f, paint)
    return bitmap
}
