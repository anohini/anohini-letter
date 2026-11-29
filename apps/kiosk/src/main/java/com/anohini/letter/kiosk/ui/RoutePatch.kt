package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.brand
import com.anohini.letter.designsystem.routeThreadColor

/** On the card: about 160 px wide on a Pixel (420 dpi), so the word reads at arm's length. */
private val PATCH_WIDTH = 62.dp

/** The card's running stitch: the told note's route thread (silver-grey in the cloud), Warm Gold otherwise. */
internal fun routeStitchColor(route: NoteRoute): Color =
    when (route) {
        NoteRoute.CLOUD -> routeThreadColor(ProcessingSource.IN_CLOUD)
        NoteRoute.ON_DEVICE, NoteRoute.NONE -> AnohiniColors.WarmGold
    }

/** The side of the hybrid split a route names, or null for [NoteRoute.NONE]. */
private fun NoteRoute.processingSource(): ProcessingSource? =
    when (this) {
        NoteRoute.ON_DEVICE -> ProcessingSource.ON_DEVICE
        NoteRoute.CLOUD -> ProcessingSource.IN_CLOUD
        NoteRoute.NONE -> null
    }

/**
 * The embroidered badge (the shared [com.anohini.letter.designsystem.RoutePatch]) for a note
 * Ano wrote: gold "On device" or silver "On cloud", [PATCH_WIDTH] wide unless [modifier]
 * sets a fixed size (e.g. fillMaxSize in a sized slot). Nothing for [NoteRoute.NONE]. Its
 * soft shadow is 3 dp at [DATE_PATCH_WIDTH_DP] wide and scales with it; it changes no
 * layout. [dimmed] lays the room's night veil over the badge's own stitches only, never
 * over its shadow, which stays as dark as the felt's.
 * TalkBack: "Written on this device" / "Written in the cloud".
 */
@Composable
internal fun RoutePatch(route: NoteRoute, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val source = route.processingSource() ?: return
    com.anohini.letter.designsystem.RoutePatch(
        source = source,
        contentDescription = routeWordDescription(route),
        width = PATCH_WIDTH,
        modifier = modifier,
        dimmed = dimmed
    )
}

/**
 * Beside the room's date: the patch of the side that wrote the last note on this terminal
 * ([lastNoteRoute]; an earlier run's last note until this run's first), so it reads as the
 * current mode and is always true; nothing if no note was ever written. It fills the slot its parent sizes ([datePatchPlacement]), which is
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
