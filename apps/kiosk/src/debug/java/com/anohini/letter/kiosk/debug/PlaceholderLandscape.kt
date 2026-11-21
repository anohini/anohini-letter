package com.anohini.letter.kiosk.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

private const val LANDSCAPE_WIDTH = 1400
private const val LANDSCAPE_HEIGHT = 1000

/** Colours of a placeholder landscape: sky top and bottom, sun, far and near hills, lake. */
internal class LandscapePalette(
    val skyTop: Int,
    val skyBottom: Int,
    val sun: Int,
    val farHills: Int,
    val nearHills: Int,
    val lake: Int
)

internal val DAY_PALETTE = LandscapePalette(
    skyTop = Color.rgb(120, 180, 230),
    skyBottom = Color.rgb(225, 238, 245),
    sun = Color.rgb(250, 210, 90),
    farHills = Color.rgb(130, 170, 120),
    nearHills = Color.rgb(90, 145, 85),
    lake = Color.rgb(110, 165, 205)
)

internal val SUNSET_PALETTE = LandscapePalette(
    skyTop = Color.rgb(120, 90, 160),
    skyBottom = Color.rgb(250, 180, 120),
    sun = Color.rgb(250, 120, 70),
    farHills = Color.rgb(150, 110, 130),
    nearHills = Color.rgb(90, 80, 110),
    lake = Color.rgb(230, 150, 120)
)

/**
 * A simple drawn landscape standing in for a family photo in debug builds (never a real
 * photo, so screenshots are safe): sky, sun, two rows of hills, a lake, a tree and a
 * small house.
 */
internal fun placeholderLandscape(palette: LandscapePalette = DAY_PALETTE): Bitmap {
    val bitmap = Bitmap.createBitmap(LANDSCAPE_WIDTH, LANDSCAPE_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val w = LANDSCAPE_WIDTH.toFloat()
    val h = LANDSCAPE_HEIGHT.toFloat()
    paint.shader = LinearGradient(0f, 0f, 0f, h * 0.6f, palette.skyTop, palette.skyBottom, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    paint.shader = null
    paint.color = palette.sun
    canvas.drawCircle(w * 0.78f, h * 0.2f, 80f, paint)
    hill(canvas, paint, palette.farHills, h * 0.55f, 140f)
    hill(canvas, paint, palette.nearHills, h * 0.68f, 110f)
    paint.color = palette.lake
    canvas.drawOval(w * 0.05f, h * 0.78f, w * 0.55f, h * 0.95f, paint)
    paint.color = Color.rgb(110, 80, 50)
    canvas.drawRect(w * 0.70f, h * 0.55f, w * 0.72f, h * 0.75f, paint)
    paint.color = Color.rgb(60, 120, 60)
    canvas.drawCircle(w * 0.71f, h * 0.52f, 70f, paint)
    paint.color = Color.rgb(240, 235, 220)
    canvas.drawRect(w * 0.82f, h * 0.62f, w * 0.92f, h * 0.74f, paint)
    paint.color = Color.rgb(190, 80, 60)
    val roof = Path().apply {
        moveTo(w * 0.80f, h * 0.62f)
        lineTo(w * 0.87f, h * 0.53f)
        lineTo(w * 0.94f, h * 0.62f)
        close()
    }
    canvas.drawPath(roof, paint)
    return bitmap
}

private fun hill(canvas: Canvas, paint: Paint, color: Int, baseline: Float, amplitude: Float) {
    val w = LANDSCAPE_WIDTH.toFloat()
    val path = Path().apply {
        moveTo(0f, LANDSCAPE_HEIGHT.toFloat())
        lineTo(0f, baseline)
        cubicTo(w * 0.25f, baseline - amplitude, w * 0.5f, baseline + amplitude * 0.5f, w * 0.75f, baseline - amplitude * 0.6f)
        cubicTo(w * 0.85f, baseline - amplitude, w * 0.95f, baseline - amplitude * 0.2f, w, baseline)
        lineTo(w, LANDSCAPE_HEIGHT.toFloat())
        close()
    }
    paint.color = color
    canvas.drawPath(path, paint)
}
