package com.anohini.letter.family.ui

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.RoutePatch
import com.anohini.letter.family.photos.inSampleSizeFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What TalkBack says for the silver patch on Ano's pictures. */
const val PICTURE_CLOUD_LABEL = "Drawn in the cloud"

/** The patch on a picture: a little smaller than a letter's, so it reads as the picture's own. */
private val PICTURE_PATCH_WIDTH = 64.dp

/**
 * A stored picture ([jpeg], identified by [key]) decoded off the main thread, at least
 * [decodePx] on the long edge; null while decoding or when the JPEG cannot be read.
 */
@Composable
fun rememberPictureImage(key: String, jpeg: ByteArray?, decodePx: Int): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = null, key, decodePx) {
        value = jpeg?.let { withContext(Dispatchers.Default) { decodePicture(it, decodePx) } }
    }
    return image
}

/** The silver "ON CLOUD" patch: every picture of Ano's is drawn in the cloud. */
@Composable
fun CloudPicturePatch(modifier: Modifier = Modifier, width: Dp = PICTURE_PATCH_WIDTH) {
    RoutePatch(source = ProcessingSource.IN_CLOUD, contentDescription = PICTURE_CLOUD_LABEL, width = width, modifier = modifier)
}

private fun decodePicture(jpeg: ByteArray, decodePx: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = inSampleSizeFor(bounds.outWidth, bounds.outHeight, decodePx)
    }
    return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)?.asImageBitmap()
}
