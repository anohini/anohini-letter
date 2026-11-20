package com.anohini.letter.kiosk.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Text changes on the felt cross-fade over this long. */
internal const val FELT_TEXT_FADE_MILLIS = 300

private val NOTE_CORNER = 24.dp
private val NOTE_ELEVATION = 8.dp
private val NOTE_PADDING_HORIZONTAL = 24.dp
private val NOTE_PADDING_TOP = 16.dp

/** Deeper than the top: a photo print may rest over this strip, never over the text. */
internal val NOTE_PADDING_BOTTOM = 24.dp

/**
 * The latest caption (or a calm note) as a felt patch pinned to the wall: ivory felt with
 * a gold running stitch. A header line (the time, or "Writing a note..." while a caption
 * is written) with the bead at its end (route, or pulsing gold while writing), then the
 * text.
 *
 * Its size never changes with what it shows: the header line is always there and the
 * text always reserves [maxLines] lines, so neither the captioning flag, a new caption,
 * nor a calm note moves anything. Only a larger font scale makes it taller. Changes
 * cross-fade.
 */
@Composable
internal fun RoomNoteCard(note: RoomNote, isCaptioning: Boolean, maxLines: Int, modifier: Modifier = Modifier) {
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(NOTE_CORNER),
        elevation = NOTE_ELEVATION,
        stitched = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = NOTE_PADDING_HORIZONTAL, end = NOTE_PADDING_HORIZONTAL, top = NOTE_PADDING_TOP, bottom = NOTE_PADDING_BOTTOM),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NoteHeaderRow(noteHeaderFor(note, isCaptioning))
            FadingText(targetState = note) { shown ->
                Text(
                    text = shown.text,
                    style = RoomType.note,
                    color = if (shown.calm) FeltInkMuted else FeltInk,
                    minLines = maxLines,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun NoteHeaderRow(header: NoteHeader) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = BEAD_SIZE),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FadingText(targetState = header.label, modifier = Modifier.weight(1f)) { label ->
            // One line, always: the header never grows, whatever it says.
            Text(text = label.orEmpty(), style = RoomType.label, color = FeltInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        NoteBeadView(header.bead)
    }
}

/** Cross-fades between states without animating size (the slots are fixed). */
@Composable
internal fun <T> FadingText(targetState: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    AnimatedContent(
        targetState = targetState,
        transitionSpec = {
            (fadeIn(tween(FELT_TEXT_FADE_MILLIS)) togetherWith fadeOut(tween(FELT_TEXT_FADE_MILLIS))).using(null)
        },
        contentAlignment = Alignment.TopStart,
        modifier = modifier,
        label = "feltText"
    ) { content(it) }
}
