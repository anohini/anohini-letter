package com.anohini.letter.kiosk.pictures

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.FrameSize
import java.io.ByteArrayOutputStream

/** Even the smallest, lowest-quality JPEG of the drawing is over [MAX_PICTURE_JPEG_BYTES]. */
class PictureTooLargeException : Exception("The drawn picture does not fit even after resizing.")

/**
 * The "Add a person" shot as sent once to draw the character: the whole camera frame
 * (already upright), scaled to [CHARACTER_PHOTO_EDGE_PX] on the long edge and compressed
 * within [MAX_CHARACTER_PHOTO_BYTES]. In memory only, never written anywhere; the JPEG
 * carries no metadata (`Bitmap.compress` writes none). Null when it does not fit. The
 * caller keeps (and recycles) [frame].
 */
fun encodeCharacterPhoto(frame: Bitmap): ByteArray? =
    characterPhotoJpeg(frame.width, frame.height) { size, quality -> compressScaled(frame, size, quality) }

/**
 * The model's drawing as a JPEG that fits one Firestore field ([fitPictureJpeg]), as the
 * family app fits it: scaled down to [maxEdge] (then smaller if needed) and compressed
 * from quality 85 down. No metadata.
 */
fun fitDrawing(bitmap: Bitmap, maxEdge: Int = CHARACTER_EDGE_PX): ByteArray =
    fitPictureJpeg(bitmap.width, bitmap.height, maxEdge) { size, quality -> compressScaled(bitmap, size, quality) }
        ?: throw PictureTooLargeException()

/** [source] at [size] as a JPEG of [quality]; a scaled copy is recycled here, [source] is not. */
private fun compressScaled(source: Bitmap, size: FrameSize, quality: Int): ByteArray {
    val scaled = if (size.width == source.width && size.height == source.height) {
        source
    } else {
        Bitmap.createScaledBitmap(source, size.width, size.height, true)
    }
    try {
        return ByteArrayOutputStream().use { out ->
            check(scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "JPEG encoding failed" }
            out.toByteArray()
        }
    } finally {
        if (scaled !== source) scaled.recycle()
    }
}
