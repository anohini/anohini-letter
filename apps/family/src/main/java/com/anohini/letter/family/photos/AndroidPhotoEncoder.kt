package com.anohini.letter.family.photos

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Decodes a picked image with downsampling, turns it upright, scales it to at
 * most [maxEdge] on the long edge, and re-encodes it as JPEG under [limitBytes]
 * (a photo for the frame: [MAX_PHOTO_EDGE_PX], [MAX_PHOTO_BYTES]; a person's face
 * photo has its own, smaller limits). `Bitmap.compress` writes no EXIF, so
 * location and camera metadata never leave the phone.
 */
class AndroidPhotoEncoder(
    context: Context,
    private val maxEdge: Int = MAX_PHOTO_EDGE_PX,
    private val limitBytes: Int = MAX_PHOTO_BYTES
) : PhotoEncoder {

    private val resolver: ContentResolver = context.applicationContext.contentResolver

    override suspend fun encode(uri: String): EncodedPhoto = withContext(Dispatchers.IO) {
        val parsed = Uri.parse(uri)
        val upright = try {
            decodeUpright(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PhotoUnreadableException(e)
        }
        try {
            compressWithinLimit(upright)
        } finally {
            upright.recycle()
        }
    }

    /** Decoded at a reduced sample size, rotated upright, and scaled to the target size. */
    private fun decodeUpright(uri: Uri): Bitmap {
        val bounds = readBounds(uri)
        val options = BitmapFactory.Options().apply {
            inSampleSize = inSampleSizeFor(bounds.width, bounds.height, maxEdge)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw PhotoUnreadableException()
        val fix = orientationFix(readExifOrientation(uri))
        val target = fix.apply(PixelSize(decoded.width, decoded.height)).let { targetSize(it.width, it.height, maxEdge) }
        return transform(decoded, fix, target)
    }

    private fun readBounds(uri: Uri): PixelSize {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) throw PhotoUnreadableException()
        return PixelSize(options.outWidth, options.outHeight)
    }

    /** EXIF is read only to orient the pixels; it is not copied into the output. */
    private fun readExifOrientation(uri: Uri): Int =
        try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

    private fun transform(source: Bitmap, fix: OrientationFix, target: PixelSize): Bitmap {
        val oriented = fix.apply(PixelSize(source.width, source.height))
        val matrix = Matrix().apply {
            setRotate(fix.rotationDegrees.toFloat())
            if (fix.mirror) postScale(-1f, 1f)
            postScale(target.width.toFloat() / oriented.width, target.height.toFloat() / oriented.height)
        }
        val result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (result !== source) source.recycle()
        return result
    }

    private fun compressWithinLimit(bitmap: Bitmap): EncodedPhoto {
        val fit = firstJpegWithinLimit(qualityLadder(), limitBytes) { quality ->
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
        } ?: throw PhotoTooLargeException()
        return EncodedPhoto(jpeg = fit.bytes, width = bitmap.width, height = bitmap.height)
    }
}
