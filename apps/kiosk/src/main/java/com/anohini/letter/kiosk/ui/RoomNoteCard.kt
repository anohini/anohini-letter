package com.anohini.letter.kiosk.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors

/** The header line is always this tall (at font scale 1), whatever it shows. */
private val NOTE_HEADER_MIN_HEIGHT = 24.dp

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
 * a running stitch in the shown note's route thread (gold on device, silver in the cloud).
 * A header line (the note's time, with a small pulsing "Writing..." after it while a
 * caption is written) with the route word embroidered at its end ([RouteStitchMark]),
 * then the text.
 *
 * Its size never changes with what it shows: the header line is always there and the
 * text always reserves [maxLines] lines, so neither the captioning flag, a new caption,
 * nor a calm note moves anything. Only a larger font scale makes it taller. Changes
 * cross-fade.
 */
@Composable
internal fun RoomNoteCard(note: RoomNote, isCaptioning: Boolean, maxLines: Int, modifier: Modifier = Modifier) {
    val header = noteHeaderFor(note, isCaptioning)
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(NOTE_CORNER),
        elevation = NOTE_ELEVATION,
        stitched = true,
        stitchColor = routeStitchColor(header.route),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = NOTE_PADDING_HORIZONTAL, end = NOTE_PADDING_HORIZONTAL, top = NOTE_PADDING_TOP, bottom = NOTE_PADDING_BOTTOM),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NoteHeaderRow(header)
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
        modifier = Modifier.fillMaxWidth().heightIn(min = NOTE_HEADER_MIN_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // One line, always: the header never grows, whatever it says.
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            FadingText(targetState = header.timeLabel) { label ->
                Text(text = label.orEmpty(), style = RoomType.label, color = FeltInkMuted, maxLines = 1)
            }
            AnimatedVisibility(visible = header.writing, enter = fadeIn(tween(FELT_TEXT_FADE_MILLIS)), exit = fadeOut(tween(FELT_TEXT_FADE_MILLIS))) {
                WritingIndicator(afterTime = header.timeLabel != null)
            }
        }
        RouteStitchMark(header.route)
    }
}

private val WRITING_DOT_SIZE = 8.dp

/** " · (pulsing gold dot) Writing..." after the time, on the same line, read as "Writing a note". */
@Composable
private fun WritingIndicator(afterTime: Boolean) {
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = WRITING_DESCRIPTION },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (afterTime) Text(text = " \u00B7", style = RoomType.label, color = FeltInkMuted, maxLines = 1)
        PulsingGoldDot()
        Text(text = WRITING_LABEL, style = RoomType.label, color = FeltInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PulsingGoldDot() {
    val pulse = rememberInfiniteTransition(label = "writingDot")
    val alpha by pulse.animateFloat(
        initialValue = WRITING_DOT_MIN_ALPHA,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WRITING_DOT_PULSE_MILLIS), RepeatMode.Reverse),
        label = "writingDotAlpha"
    )
    Box(
        modifier = Modifier
            .size(WRITING_DOT_SIZE)
            .graphicsLayer { this.alpha = alpha }
            .background(AnohiniColors.WarmGold, CircleShape)
    )
}

private const val WRITING_DOT_MIN_ALPHA = 0.3f
private const val WRITING_DOT_PULSE_MILLIS = 900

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
