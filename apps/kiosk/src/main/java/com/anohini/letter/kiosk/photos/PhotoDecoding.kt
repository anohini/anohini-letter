package com.anohini.letter.kiosk.photos

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * Largest power-of-two sample size that still leaves both edges at least as large as
 * the target, so drawing the photo at the target size never has to upscale.
 */
fun sampleSizeFor(srcWidth: Int, srcHeight: Int, reqWidth: Int, reqHeight: Int): Int {
    if (srcWidth <= 0 || srcHeight <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
    var sample = 1
    while (srcWidth / (sample * 2) >= reqWidth && srcHeight / (sample * 2) >= reqHeight) {
        sample *= 2
    }
    return sample
}

/**
 * Decodes [jpeg] downsampled to about [reqWidth] x [reqHeight] (both edges at least
 * that large). Call off the main thread. Returns null when the bytes are not a
 * decodable image.
 */
fun decodeSampled(jpeg: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? =
    decodeWithTarget(jpeg) { _, _ -> PixelSize(reqWidth, reqHeight) }

/**
 * Decodes [jpeg] for a frame of [frameWidth] x [frameHeight], downsampled just enough
 * for the way it will be drawn ([photoFit] on the photo's real size, read from the
 * header first). Call off the main thread. Returns null when the bytes are not a
 * decodable image. Sampling keeps the aspect ratio, so the caller can re-derive the
 * fit from the bitmap's width and height.
 */
fun decodeForFrame(jpeg: ByteArray, frameWidth: Int, frameHeight: Int): Bitmap? =
    decodeWithTarget(jpeg) { width, height ->
        val fit = photoFit(width, height, frameWidth, frameHeight)
        decodeTargetSize(width, height, frameWidth, frameHeight, fit)
    }

/** Reads the header once, then decodes with the sample size for [targetFor]'s size. */
private inline fun decodeWithTarget(jpeg: ByteArray, targetFor: (Int, Int) -> PixelSize): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
    val width = bounds.outWidth
    val height = bounds.outHeight
    if (width <= 0 || height <= 0) return null
    val target = targetFor(width, height)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(width, height, target.width, target.height)
    }
    return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)
}
