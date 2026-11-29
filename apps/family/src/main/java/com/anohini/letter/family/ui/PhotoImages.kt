package com.anohini.letter.family.ui

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.photos.inSampleSizeFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [photo] decoded off the main thread, at least [decodePx] on the long edge (then cropped by
 * the caller); null while decoding, for no photo, or when the JPEG cannot be read. The last
 * image stays until the next one is ready.
 */
@Composable
fun rememberSentPhotoImage(photo: SentPhoto?, decodePx: Int): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = null, photo?.id, decodePx) {
        value = photo?.let { withContext(Dispatchers.Default) { decodeSentPhoto(it.jpeg, decodePx) } }
    }
    return image
}

private fun decodeSentPhoto(jpeg: ByteArray, decodePx: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = inSampleSizeFor(bounds.outWidth, bounds.outHeight, decodePx)
    }
    return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)?.asImageBitmap()
}
