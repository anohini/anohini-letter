package com.anohini.letter.kiosk.pictures

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.FrameSize
import com.anohini.letter.kiosk.faces.FaceBox
import com.anohini.letter.kiosk.faces.headAndShouldersCrop
import java.io.ByteArrayOutputStream

/** Even the smallest, lowest-quality JPEG of the drawing is over [MAX_PICTURE_JPEG_BYTES]. */
class PictureTooLargeException : Exception("The drawn picture does not fit even after resizing.")

/**
 * The "Add a person" shot as the person's face photo (`people/{id}.face`): the head and
 * shoulders around [face] (the whole frame when there is no box), long edge at most
 * [FACE_PHOTO_EDGE_PX], within [MAX_FACE_JPEG_BYTES]. Made in memory; the JPEG carries no
 * metadata (`Bitmap.compress` writes none). Null when it does not fit. The caller keeps
 * (and recycles) [frame], which is already upright.
 */
fun encodeFacePhoto(frame: Bitmap, face: FaceBox?): ByteArray? {
    val crop = face?.let { headAndShouldersCrop(it, frame.width, frame.height) }
    val part = if (crop == null) frame else Bitmap.createBitmap(frame, crop.left, crop.top, crop.width, crop.height)
    try {
        return fitFacePhotoJpeg(part.width, part.height) { size, quality -> compressScaled(part, size, quality) }
    } finally {
        if (part !== frame) part.recycle()
    }
}

/**
 * The model's drawing as a JPEG that fits one Firestore field ([fitPictureJpeg]), as the
 * family app fits it: scaled down to [maxEdge] (then smaller if needed) and compressed
 * from quality 85 down. No metadata.
 */
fun fitDrawing(bitmap: Bitmap, maxEdge: Int = PORTRAIT_EDGE_PX): ByteArray =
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
