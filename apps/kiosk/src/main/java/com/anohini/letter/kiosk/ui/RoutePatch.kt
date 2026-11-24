package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.R

/** Silver thread is Soft Silver taken this far towards Deep Indigo, so it shows on ivory felt. */
private const val SILVER_THREAD_DEPTH = 0.25f

/** Canvas of the patch images (source pixels, as delivered); both share one lettering scale. */
internal const val PATCH_SOURCE_WIDTH = 640f
internal const val PATCH_SOURCE_HEIGHT = 220f

/** On the card: about 160 px wide on a Pixel (420 dpi), so the word reads at arm's length. */
private val PATCH_WIDTH = 62.dp
private val PATCH_HEIGHT: Dp = PATCH_WIDTH * PATCH_SOURCE_HEIGHT / PATCH_SOURCE_WIDTH

/** Ironed on by hand: a slight tilt. */
private const val PATCH_TILT_DEGREES = 4f

/** The card's running stitch: the told note's route thread (silver-grey in the cloud), Warm Gold otherwise. */
internal fun routeStitchColor(route: NoteRoute): Color =
    when (route) {
        NoteRoute.CLOUD -> lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, SILVER_THREAD_DEPTH)
        NoteRoute.ON_DEVICE, NoteRoute.NONE -> AnohiniColors.WarmGold
    }

/**
 * The contour-cut embroidered word patch for a note Ano wrote: gold "On device" or silver
 * "On cloud", slightly tilted, [PATCH_WIDTH] wide unless [modifier] sets a fixed size
 * (e.g. fillMaxSize in a sized slot). Nothing for [NoteRoute.NONE]. [dimmed] lays the
 * room's night veil over the patch's own stitches only (not its transparent canvas).
 * TalkBack: "Written on this device" / "Written in the cloud".
 */
@Composable
internal fun RoutePatch(route: NoteRoute, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val drawable = when (route) {
        NoteRoute.ON_DEVICE -> R.drawable.patch_word_on_device
        NoteRoute.CLOUD -> R.drawable.patch_word_on_cloud
        NoteRoute.NONE -> return
    }
    Image(
        painter = painterResource(drawable),
        contentDescription = routeWordDescription(route),
        colorFilter = if (dimmed) NIGHT_PATCH_VEIL else null,
        modifier = modifier
            .rotate(PATCH_TILT_DEGREES)
            .size(width = PATCH_WIDTH, height = PATCH_HEIGHT)
    )
}

/** The room's night veil (as on the felt), on the patch's stitches only. */
private val NIGHT_PATCH_VEIL = ColorFilter.tint(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA), BlendMode.SrcAtop)

/**
 * Beside the room's date: the patch of the side that wrote the last note of this session
 * ([lastNoteRoute]), so it reads as the current mode and is always true; nothing before
 * the first note. It fills the slot its parent sizes ([datePatchPlacement]), which is
 * laid out whatever it shows, so nothing moves; a change cross-fades ([FadingText]). It
 * dims with the room at night.
 */
@Composable
internal fun LastNoteRoutePatch(route: NoteRoute, modifier: Modifier = Modifier) {
    val night = MaterialTheme.brand.isNight
    Box(modifier = modifier) {
        FadingText(targetState = route, modifier = Modifier.fillMaxSize()) { shown ->
            RoutePatch(shown, modifier = Modifier.fillMaxSize(), dimmed = night)
        }
    }
}
