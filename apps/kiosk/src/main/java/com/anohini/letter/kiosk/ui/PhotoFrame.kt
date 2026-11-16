package com.anohini.letter.kiosk.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.anohini.letter.kiosk.photos.BoundedCache
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.photos.SLIDE_INTERVAL_MILLIS
import com.anohini.letter.kiosk.photos.decodeSampled
import com.anohini.letter.kiosk.photos.nextPhotoId
import com.anohini.letter.kiosk.photos.photoAfterListChange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val CROSSFADE_MILLIS = 1_500

/** Previous (still fading out), current, and prefetched next photo. */
private const val DECODED_PHOTO_CACHE_SIZE = 3

/**
 * Idle photo frame: the family's photos, newest first, crossfading every 30 seconds.
 * Draws nothing when there are no photos, so the calm ivory background shows through.
 *
 * These are photos the family sent on purpose. They never touch the camera or the
 * captioning pipeline.
 */
@Composable
fun PhotoFrameLayer(photos: List<HomePhoto>, modifier: Modifier = Modifier) {
    if (photos.isEmpty()) return
    BoxWithConstraints(modifier = modifier) {
        val currentId = rememberSlideshow(photos)
        val image = rememberDecodedPhoto(photos, currentId, constraints.maxWidth, constraints.maxHeight)
        Crossfade(targetState = image, animationSpec = tween(CROSSFADE_MILLIS), label = "photoFrame") { bitmap ->
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** The ID of the photo on screen; advances every [SLIDE_INTERVAL_MILLIS]. */
@Composable
private fun rememberSlideshow(photos: List<HomePhoto>): String? {
    val ids = photos.map { it.id }
    var currentId by remember { mutableStateOf<String?>(null) }
    var knownIds by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(ids) {
        currentId = photoAfterListChange(knownIds, ids, currentId)
        knownIds = ids
        while (true) {
            delay(SLIDE_INTERVAL_MILLIS)
            currentId = nextPhotoId(ids, currentId)
        }
    }
    return currentId
}

/**
 * Decodes the current photo (and prefetches the next) off the main thread, downsampled
 * to the frame size. Bitmaps are cached for the current list only.
 */
@Composable
private fun rememberDecodedPhoto(
    photos: List<HomePhoto>,
    currentId: String?,
    widthPx: Int,
    heightPx: Int
): ImageBitmap? {
    val cache = remember(widthPx, heightPx) { BoundedCache<ImageBitmap>(DECODED_PHOTO_CACHE_SIZE) }
    val decoded by produceState<ImageBitmap?>(null, photos, currentId, cache) {
        val ids = photos.map { it.id }
        cache.retainOnly(ids.toSet())
        val current = photos.firstOrNull { it.id == currentId } ?: return@produceState
        decodeCached(cache, current, widthPx, heightPx)?.let { value = it }
        val next = photos.firstOrNull { it.id == nextPhotoId(ids, currentId) }
        if (next != null && next.id != current.id) decodeCached(cache, next, widthPx, heightPx)
    }
    return decoded
}

private suspend fun decodeCached(
    cache: BoundedCache<ImageBitmap>,
    photo: HomePhoto,
    widthPx: Int,
    heightPx: Int
): ImageBitmap? {
    cache.get(photo.id)?.let { return it }
    val bitmap = withContext(Dispatchers.Default) {
        decodeSampled(photo.jpeg, widthPx, heightPx)?.asImageBitmap()
    } ?: return null
    cache.put(photo.id, bitmap)
    return bitmap
}
