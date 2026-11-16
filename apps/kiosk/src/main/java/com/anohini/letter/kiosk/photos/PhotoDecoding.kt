package com.anohini.letter.kiosk.photos

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * Largest power-of-two sample size that still leaves both edges at least as large as
 * the target, so a center crop (ContentScale.Crop) never has to upscale.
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
 * Decodes [jpeg] downsampled to about [reqWidth] x [reqHeight]. Call off the main
 * thread. Returns null when the bytes are not a decodable image.
 */
fun decodeSampled(jpeg: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
    }
    return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)
}
