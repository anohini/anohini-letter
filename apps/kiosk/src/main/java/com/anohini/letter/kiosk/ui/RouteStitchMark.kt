package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.anohini.letter.designsystem.AnohiniColors

/** Silver thread is Soft Silver taken this far towards Deep Indigo, so it shows on ivory felt. */
private const val SILVER_THREAD_DEPTH = 0.25f

/** Embroidered words are sewn in a deeper shade of their thread, so they stay readable. */
private const val WORD_THREAD_DEPTH = 0.35f

/** The card's running stitch for the shown note's route: gold on device (and before any note), silver-grey in the cloud. */
internal fun routeStitchColor(route: NoteRoute): Color =
    when (route) {
        NoteRoute.CLOUD -> lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, SILVER_THREAD_DEPTH)
        NoteRoute.ON_DEVICE, NoteRoute.NONE -> AnohiniColors.WarmGold
    }

private fun routeWordColor(route: NoteRoute): Color =
    when (route) {
        NoteRoute.CLOUD -> lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, WORD_THREAD_DEPTH + SILVER_THREAD_DEPTH)
        NoteRoute.ON_DEVICE, NoteRoute.NONE -> lerp(AnohiniColors.WarmGold, AnohiniColors.DeepIndigo, WORD_THREAD_DEPTH)
    }

/**
 * The route word embroidered into the note card's top-right corner, straight on the felt
 * (no tag): "On device" in gold thread, "On cloud" in silver thread. Nothing before any
 * note. TalkBack: "Written on this device" / "Written in the cloud".
 *
 * Placeholder: the word is drawn as text in the thread color until the embroidered images
 * (stitch-on-device / stitch-on-cloud: gold thread with a small sun, silver thread with a
 * small moon) are in res/drawable-nodpi; then only the inside of this function changes,
 * to an Image of the matching drawable sized by its height.
 */
@Composable
internal fun RouteStitchMark(route: NoteRoute, modifier: Modifier = Modifier) {
    val text = routeWordText(route) ?: return
    val description = routeWordDescription(route) ?: return
    Box(modifier = modifier.clearAndSetSemantics { contentDescription = description }, contentAlignment = Alignment.CenterEnd) {
        Text(text = text, style = RoomType.routeWord, color = routeWordColor(route), maxLines = 1)
    }
}
