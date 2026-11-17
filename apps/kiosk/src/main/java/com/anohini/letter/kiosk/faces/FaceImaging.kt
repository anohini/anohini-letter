package com.anohini.letter.kiosk.faces

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.anohini.letter.kiosk.photos.decodeSampled
import java.io.ByteArrayOutputStream

private const val FACE_JPEG_QUALITY = 90

/** Sample photos are decoded to about this size before face detection. */
private const val SAMPLE_DECODE_EDGE = 1024

/**
 * Draws [crop] of [source] into a new [size] x [size] bitmap in one step, so no
 * intermediate bitmap is created. The caller owns (and recycles) both bitmaps.
 */
fun cropSquare(source: Bitmap, crop: SquareCrop, size: Int = FACE_TILE_SIZE): Bitmap {
    val target = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val src = Rect(crop.left, crop.top, crop.left + crop.size, crop.top + crop.size)
    Canvas(target).drawBitmap(source, src, Rect(0, 0, size, size), Paint(Paint.FILTER_BITMAP_FLAG))
    return target
}

fun encodeFaceJpeg(face: Bitmap): ByteArray =
    ByteArrayOutputStream().use { out ->
        check(face.compress(Bitmap.CompressFormat.JPEG, FACE_JPEG_QUALITY, out)) { "JPEG encoding failed" }
        out.toByteArray()
    }

fun decodeFaceJpeg(jpeg: ByteArray): Bitmap? = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)

/** Debug sample import: decodes a photo downsampled for detection. Null if undecodable. */
fun decodeSamplePhoto(bytes: ByteArray): Bitmap? = decodeSampled(bytes, SAMPLE_DECODE_EDGE, SAMPLE_DECODE_EDGE)
