package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.R

/** Silver thread is Soft Silver taken this far towards Deep Indigo, so it shows on ivory felt. */
private const val SILVER_THREAD_DEPTH = 0.25f

/** Canvas of the patch images (source pixels, as delivered); both share one lettering scale. */
private const val PATCH_SOURCE_WIDTH = 640f
private const val PATCH_SOURCE_HEIGHT = 220f

/** About 160 px wide on a Pixel (420 dpi): the word reads at arm's length. */
private val PATCH_WIDTH = 62.dp

/** Ironed on by hand: a slight tilt. */
private const val PATCH_TILT_DEGREES = 4f

/** The card's running stitch: the told note's route thread (silver-grey in the cloud), Warm Gold otherwise. */
internal fun routeStitchColor(route: NoteRoute): Color =
    when (route) {
        NoteRoute.CLOUD -> lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, SILVER_THREAD_DEPTH)
        NoteRoute.ON_DEVICE, NoteRoute.NONE -> AnohiniColors.WarmGold
    }

/**
 * The contour-cut embroidered word patch for a note Ano just told the family about:
 * gold "On device" or silver "On cloud", slightly tilted. Nothing for [NoteRoute.NONE].
 * TalkBack: "Written on this device" / "Written in the cloud".
 */
@Composable
internal fun RoutePatch(route: NoteRoute, modifier: Modifier = Modifier) {
    val drawable = when (route) {
        NoteRoute.ON_DEVICE -> R.drawable.patch_word_on_device
        NoteRoute.CLOUD -> R.drawable.patch_word_on_cloud
        NoteRoute.NONE -> return
    }
    Image(
        painter = painterResource(drawable),
        contentDescription = routeWordDescription(route),
        modifier = modifier
            .rotate(PATCH_TILT_DEGREES)
            .size(width = PATCH_WIDTH, height = PATCH_WIDTH * PATCH_SOURCE_HEIGHT / PATCH_SOURCE_WIDTH)
    )
}
