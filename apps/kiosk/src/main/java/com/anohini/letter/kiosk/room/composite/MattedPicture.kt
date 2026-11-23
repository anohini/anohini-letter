package com.anohini.letter.kiosk.room.composite

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.graphics.toArgb
import com.anohini.letter.designsystem.AnohiniColors

/** The mat is the brand's raised paper. */
private val MAT_ARGB = AnohiniColors.PaperRaised.toArgb()

/** The mat's cut edge around the photo: the same paper a little darker. */
private val BEVEL_ARGB = darken(MAT_ARGB, MAT_BEVEL_DARKEN)

/**
 * [photo] ready for the wall frame's print of the shape [printAspect] (width / height):
 * portrait and square photos whole on a paper mat of the print's shape ([matLayout]), so
 * the effects' centre crop keeps all of it; landscape photos (and sizes [matLayout]
 * declines) are returned as they are, for the effects to crop. A matted picture is a new
 * bitmap; [photo] is never changed or recycled. Call off the main thread.
 */
fun matForWall(photo: Bitmap, printAspect: Float): Bitmap {
    val layout = matLayout(photo.width, photo.height, printAspect) ?: return photo
    val matted = Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(matted)
    canvas.drawColor(MAT_ARGB)
    val opening = layout.photo.toRect()
    val bevel = Rect(
        opening.left - layout.bevel,
        opening.top - layout.bevel,
        opening.right + layout.bevel,
        opening.bottom + layout.bevel
    )
    canvas.drawRect(bevel, Paint().apply { color = BEVEL_ARGB })
    canvas.drawBitmap(photo, null, opening, Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
    return matted
}

private fun IntRect.toRect(): Rect = Rect(left, top, right, bottom)
