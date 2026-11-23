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

/** The portrait (3:4) and square placeholders: long side as tall as the landscape. */
private const val PORTRAIT_WIDTH = 750
private const val PORTRAIT_HEIGHT = 1000
private const val SQUARE_SIDE = 1000

/** Sizes of the sun, trees and house are given for a picture whose short side is this. */
private const val UNIT_SIDE = 1000f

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
internal fun placeholderLandscape(palette: LandscapePalette = DAY_PALETTE): Bitmap =
    placeholderScene(palette, LANDSCAPE_WIDTH, LANDSCAPE_HEIGHT)

/** The same scene as a portrait (3:4) photo: the wall shows it whole on a mat. */
internal fun placeholderPortrait(palette: LandscapePalette = DAY_PALETTE): Bitmap =
    placeholderScene(palette, PORTRAIT_WIDTH, PORTRAIT_HEIGHT)

/** The same scene as a square photo: the wall shows it whole on a mat. */
internal fun placeholderSquare(palette: LandscapePalette = DAY_PALETTE): Bitmap =
    placeholderScene(palette, SQUARE_SIDE, SQUARE_SIDE)

/**
 * The placeholder scene at [width] x [height]: positions follow the picture's width and
 * height; the sun, tree and house keep their shape ([UNIT_SIDE] units of the short side).
 * The sun near the top and the lake near the bottom show whether the picture is whole.
 */
private fun placeholderScene(palette: LandscapePalette, width: Int, height: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val w = width.toFloat()
    val h = height.toFloat()
    val u = minOf(w, h) / UNIT_SIDE
    paint.shader = LinearGradient(0f, 0f, 0f, h * 0.6f, palette.skyTop, palette.skyBottom, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    paint.shader = null
    paint.color = palette.sun
    canvas.drawCircle(w * 0.78f, h * 0.2f, 80f * u, paint)
    hill(canvas, paint, palette.farHills, w, h, h * 0.55f, 140f * u)
    hill(canvas, paint, palette.nearHills, w, h, h * 0.68f, 110f * u)
    paint.color = palette.lake
    canvas.drawOval(w * 0.05f, h * 0.78f, w * 0.55f, h * 0.95f, paint)
    tree(canvas, paint, w * 0.71f, h * 0.52f, h * 0.75f, u)
    house(canvas, paint, w * 0.87f, h * 0.74f, u)
    return bitmap
}

/** A tree: trunk from under the crown at [crownY] down to [baseY]. */
private fun tree(canvas: Canvas, paint: Paint, centreX: Float, crownY: Float, baseY: Float, u: Float) {
    paint.color = Color.rgb(110, 80, 50)
    canvas.drawRect(centreX - 14f * u, crownY + 30f * u, centreX + 14f * u, baseY, paint)
    paint.color = Color.rgb(60, 120, 60)
    canvas.drawCircle(centreX, crownY, 70f * u, paint)
}

/** A small house standing on [baseY]: walls and a red roof. */
private fun house(canvas: Canvas, paint: Paint, centreX: Float, baseY: Float, u: Float) {
    val wallTop = baseY - 120f * u
    paint.color = Color.rgb(240, 235, 220)
    canvas.drawRect(centreX - 70f * u, wallTop, centreX + 70f * u, baseY, paint)
    paint.color = Color.rgb(190, 80, 60)
    val roof = Path().apply {
        moveTo(centreX - 98f * u, wallTop)
        lineTo(centreX, wallTop - 90f * u)
        lineTo(centreX + 98f * u, wallTop)
        close()
    }
    canvas.drawPath(roof, paint)
}

private fun hill(canvas: Canvas, paint: Paint, color: Int, w: Float, h: Float, baseline: Float, amplitude: Float) {
    val path = Path().apply {
        moveTo(0f, h)
        lineTo(0f, baseline)
        cubicTo(w * 0.25f, baseline - amplitude, w * 0.5f, baseline + amplitude * 0.5f, w * 0.75f, baseline - amplitude * 0.6f)
        cubicTo(w * 0.85f, baseline - amplitude, w * 0.95f, baseline - amplitude * 0.2f, w, baseline)
        lineTo(w, h)
        close()
    }
    paint.color = color
    canvas.drawPath(path, paint)
}
