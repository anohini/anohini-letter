package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.R

/** Silver thread is Soft Silver taken this far towards Deep Indigo, so it shows on ivory felt. */
private const val SILVER_THREAD_DEPTH = 0.25f

/** The card's running stitch for the shown note's route: gold on device (and before any note), silver-grey in the cloud. */
internal fun routeStitchColor(route: NoteRoute): Color =
    when (route) {
        NoteRoute.CLOUD -> lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, SILVER_THREAD_DEPTH)
        NoteRoute.ON_DEVICE, NoteRoute.NONE -> AnohiniColors.WarmGold
    }

/** Canvas size of the embroidered word images (source pixels); both share one lettering scale. */
private const val MARK_SOURCE_WIDTH = 360f
private const val MARK_SOURCE_HEIGHT = 80f

/** On a Pixel (420 dpi) this is about 136 px: the word reads at arm's length. */
private val MARK_WIDTH = 52.dp

/**
 * The route word embroidered into the note card's top-right corner, straight on the felt
 * (no tag): "On device" in gold thread with a small sun, "On cloud" in silver thread with
 * a small moon. Nothing before any note. TalkBack: "Written on this device" / "Written in
 * the cloud". Both images keep their full canvas, so the lettering has one size. Drawn
 * inside the card's felt, it dims with it at night.
 */
@Composable
internal fun RouteStitchMark(route: NoteRoute, modifier: Modifier = Modifier) {
    val drawable = when (route) {
        NoteRoute.ON_DEVICE -> R.drawable.stitch_on_device
        NoteRoute.CLOUD -> R.drawable.stitch_on_cloud
        NoteRoute.NONE -> return
    }
    val description = routeWordDescription(route) ?: return
    Image(
        painter = painterResource(drawable),
        contentDescription = description,
        modifier = modifier.size(width = MARK_WIDTH, height = MARK_WIDTH * MARK_SOURCE_HEIGHT / MARK_SOURCE_WIDTH)
    )
}
