package com.anohini.letter.kiosk.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.photos.BoundedCache
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.photos.decodeSampled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** White border of the print, like a real photo print. */
internal val PRINT_BORDER = 6.dp

/** How far the print reaches up over the card: within the card's bottom padding, so never over text. */
internal val PRINT_OVERLAP = 16.dp

/** How far the print hangs past the card's end edge. */
internal val PRINT_HANG_OUT = 12.dp

/** Room kept clear around the tilted print (its corners reach out a little). */
internal val PRINT_TILT_MARGIN = 16.dp

/** A print is small; this many pixels on its long side are plenty on any phone or tablet. */
private const val PRINT_DECODE_PX = 640
private const val PRINT_CACHE_SIZE = 3
private const val PRINT_DROP_MILLIS = 400
private const val PRINT_DROP_SCALE = 1.04f
private val PRINT_ELEVATION = 10.dp
private const val PRINT_SHADOW_ALPHA = 0.5f

/** The print's paper: white, as the printed photos that come with a letter. Not a brand color. */
private val PRINT_PAPER = Color.White

/**
 * The family's current photo as a small printed photo dropped on the note card: white
 * border, tilted a few degrees (stable per photo), soft shadow. A new photo drops in
 * (scale 1.04 to 1 with a fade). Nothing when there are no photos. Dimmed at night like
 * the room (border included). It is drawn over the card, never part of its layout.
 */
@Composable
internal fun RoomPhotoPrint(photo: HomePhoto?, cardWidth: Dp, maxHeight: Dp, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = photo,
        transitionSpec = {
            (fadeIn(tween(PRINT_DROP_MILLIS)) + scaleIn(tween(PRINT_DROP_MILLIS), initialScale = PRINT_DROP_SCALE)) togetherWith
                fadeOut(tween(PRINT_DROP_MILLIS))
        },
        contentKey = { it?.id },
        contentAlignment = Alignment.BottomEnd,
        modifier = modifier,
        label = "photoPrint"
    ) { shown ->
        if (shown != null) PrintOf(shown, cardWidth, maxHeight)
    }
}

@Composable
private fun PrintOf(photo: HomePhoto, cardWidth: Dp, maxHeight: Dp) {
    val aspect = printPictureAspect(photo.width, photo.height)
    val size = printSize(cardWidth.value, aspect, PRINT_BORDER.value, maxHeight.value) ?: return
    val bitmap = rememberPrintBitmap(photo) ?: return
    val shadowColor = AnohiniColors.DeepIndigo.copy(alpha = PRINT_SHADOW_ALPHA)
    val night = MaterialTheme.brand.isNight
    Box(
        modifier = Modifier
            .size(size.width.dp, size.height.dp)
            .rotate(printTiltDegrees(photo.id))
            .shadow(PRINT_ELEVATION, RectangleShape, ambientColor = shadowColor, spotColor = shadowColor)
            .background(PRINT_PAPER)
            // At night the whole print, border included, dims with the room.
            .drawWithContent {
                drawContent()
                if (night) drawRect(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA))
            }
            .padding(PRINT_BORDER)
    ) {
        // Family photos are shown, never described: they are personal, not interface.
        Image(bitmap = bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Decodes [photo] small, off the main thread; a few recent prints stay cached. */
@Composable
private fun rememberPrintBitmap(photo: HomePhoto): ImageBitmap? {
    val cache = remember { BoundedCache<ImageBitmap>(PRINT_CACHE_SIZE) }
    val bitmap by produceState(cache.get(photo.id), photo.id) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            decodeSampled(photo.jpeg, PRINT_DECODE_PX, PRINT_DECODE_PX)?.asImageBitmap()
        }?.also { cache.put(photo.id, it) }
    }
    return bitmap
}
