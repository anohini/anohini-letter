package com.anohini.letter.family.pictures

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/** Even the smallest, lowest-quality JPEG of the drawing is over [MAX_PICTURE_JPEG_BYTES]. */
class PictureTooLargeException : Exception("The drawn picture does not fit even after resizing.")

/**
 * The model's drawing as a JPEG that fits one Firestore field ([fitPictureJpeg]): scaled
 * down to [maxEdge] (then smaller if needed) and compressed from quality 85 down. The
 * JPEG carries no metadata (`Bitmap.compress` writes none).
 */
fun fitDrawing(bitmap: Bitmap, maxEdge: Int): ByteArray =
    fitPictureJpeg(bitmap.width, bitmap.height, maxEdge) { size, quality ->
        val scaled = if (size.width == bitmap.width && size.height == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, size.width, size.height, true)
        }
        try {
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    } ?: throw PictureTooLargeException()
