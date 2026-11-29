package com.anohini.letter.kiosk.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.NIGHT_VEIL_ALPHA
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.photos.BoundedCache
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.photos.PhotoFit
import com.anohini.letter.kiosk.photos.SLIDE_INTERVAL_MILLIS
import com.anohini.letter.kiosk.photos.decodeForFrame
import com.anohini.letter.kiosk.photos.nextPhotoId
import com.anohini.letter.kiosk.photos.photoAfterListChange
import com.anohini.letter.kiosk.photos.photoFit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val CROSSFADE_MILLIS = 1_500

/** Previous (still fading out), current, and prefetched next photo. The backdrop of a
 *  fitted photo reuses the same bitmap, so it costs no extra entry. */
private const val DECODED_PHOTO_CACHE_SIZE = 3

private val BACKDROP_BLUR = 32.dp

/** Ground-colored veil that quiets the backdrop where blur is unavailable (before API 31). */
private const val BACKDROP_VEIL_ALPHA = 0.7f

/** At night the photos are dimmed under Deep Indigo, so the frame does not glow in a dark room. */
internal const val NIGHT_PHOTO_DIM_ALPHA = NIGHT_VEIL_ALPHA

/**
 * Idle photo frame: the family's photos, newest first, crossfading every 30 seconds.
 * Draws nothing when there are no photos, so the calm ground shows through. At night
 * (the night theme, while it is night in Ano's room) the photos are dimmed under an indigo veil.
 * A photo shaped like the screen fills it; any other shape (e.g. a landscape photo on
 * a portrait screen, or a portrait photo on a landscape tablet) is shown whole over a
 * blurred copy of itself (see [photoFit]). Turning the device changes the frame size,
 * which drops the decoded-bitmap cache, so photos are decoded again for the new shape.
 *
 * These are photos the family sent on purpose. They never touch the camera or the
 * captioning pipeline.
 */
@Composable
fun PhotoFrameLayer(photos: List<HomePhoto>, modifier: Modifier = Modifier) {
    if (photos.isEmpty()) return
    BoxWithConstraints(modifier = modifier) {
        val currentId = rememberSlideshow(photos)
        val frameWidth = constraints.maxWidth
        val frameHeight = constraints.maxHeight
        val image = rememberDecodedPhoto(photos, currentId, frameWidth, frameHeight)
        Crossfade(targetState = image, animationSpec = tween(CROSSFADE_MILLIS), label = "photoFrame") { bitmap ->
            if (bitmap != null) {
                FramedPhoto(bitmap, photoFit(bitmap.width, bitmap.height, frameWidth, frameHeight))
            }
        }
        if (MaterialTheme.brand.isNight) NightDim()
    }
}

@Composable
private fun FramedPhoto(bitmap: ImageBitmap, fit: PhotoFit) {
    when (fit) {
        PhotoFit.CROP -> PhotoImage(bitmap, ContentScale.Crop, Modifier.fillMaxSize())
        PhotoFit.FIT_WITH_BACKDROP -> Box(modifier = Modifier.fillMaxSize()) {
            PhotoBackdrop(bitmap)
            PhotoImage(bitmap, ContentScale.Fit, Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun NightDim() {
    Box(modifier = Modifier.fillMaxSize().background(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA)))
}

/**
 * The same photo, filling the screen behind the whole photo: blurred on API 31+
 * (Modifier.blur is a no-op before that), otherwise veiled in the translucent ground.
 * Also behind the wall photo shown large ([LargeWallPhotoLayer]).
 */
@Composable
internal fun PhotoBackdrop(bitmap: ImageBitmap) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PhotoImage(bitmap, ContentScale.Crop, Modifier.fillMaxSize().blur(BACKDROP_BLUR))
    } else {
        PhotoImage(bitmap, ContentScale.Crop, Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.brand.ground.copy(alpha = BACKDROP_VEIL_ALPHA)))
    }
}

@Composable
private fun PhotoImage(bitmap: ImageBitmap, scale: ContentScale, modifier: Modifier) {
    Image(bitmap = bitmap, contentDescription = null, contentScale = scale, modifier = modifier)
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
 * for the frame (cover size when cropped, fitted size when shown whole). Bitmaps are cached for the current list only.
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
        decodeForFrame(photo.jpeg, widthPx, heightPx)?.asImageBitmap()
    } ?: return null
    cache.put(photo.id, bitmap)
    return bitmap
}
