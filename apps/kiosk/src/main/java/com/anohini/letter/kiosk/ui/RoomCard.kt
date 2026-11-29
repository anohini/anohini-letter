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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltInk
import com.anohini.letter.designsystem.FeltInkMuted
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.KioskUiState
import java.time.ZoneId

/** Text changes on the felt cross-fade over this long. */
internal const val FELT_TEXT_FADE_MILLIS = 300

/** The card's words take at most this many lines, and always reserve them. */
private const val CARD_BODY_LINES = 2

/** The room card's felt, shared with the family's words in the room ([RoomWordsCard]). */
internal val CARD_CORNER = 24.dp
internal val CARD_ELEVATION = 8.dp
internal val CARD_PADDING_HORIZONTAL = 24.dp
internal val CARD_PADDING_VERTICAL = 16.dp

/** Between the card's small label line and its words. */
internal val CARD_LINE_GAP = 8.dp

/** The header line is always this tall (at font scale 1), whatever it shows. */
private val CARD_HEADER_MIN_HEIGHT = 24.dp

/** The route patch sits over the card's top end corner, hanging past it like an ironed-on patch. */
private val PATCH_HANG_OUT = 12.dp
private val PATCH_RISE = 14.dp

private val WRITING_DOT_SIZE = 8.dp
private const val WRITING_DOT_MIN_ALPHA = 0.3f
private const val WRITING_DOT_PULSE_MILLIS = 900

/**
 * The kiosk card (Ano's room and the photo frame): a felt patch pinned to the wall with only words for Teruko
 * ([RoomCardMessage]): family words, "Ano told your family." (with the route patch at the
 * top end corner and the stitch in that route's thread), or a greeting. A small header
 * line (who it is from, or when) gets a pulsing "Writing..." while a note is written.
 *
 * Its size never changes with what it shows: the header line and [CARD_BODY_LINES] lines
 * of the body are always reserved; only a larger font scale (or the rare camera-off
 * notice) makes it taller. Changes cross-fade.
 */
@Composable
internal fun RoomCard(message: RoomCardMessage, isCaptioning: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        FeltPatch(
            felt = Felt.IVORY,
            shape = FeltShape(CARD_CORNER),
            elevation = CARD_ELEVATION,
            stitched = true,
            stitchColor = routeStitchColor(message.route),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = CARD_PADDING_HORIZONTAL, vertical = CARD_PADDING_VERTICAL),
                verticalArrangement = Arrangement.spacedBy(CARD_LINE_GAP)
            ) {
                CardHeader(label = message.label, writing = isCaptioning)
                CardBody(message)
            }
        }
        val night = MaterialTheme.brand.isNight
        AnimatedVisibility(
            visible = message.route != NoteRoute.NONE,
            enter = fadeIn(tween(FELT_TEXT_FADE_MILLIS)),
            exit = fadeOut(tween(FELT_TEXT_FADE_MILLIS)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                // Offsets only move the drawing: the card's size and place stay the same.
                .offset(x = PATCH_HANG_OUT, y = -PATCH_RISE)
                // It dims with the room at night, like the card under it.
                .drawWithContent {
                    drawContent()
                    if (night) drawRect(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA))
                }
        ) {
            RoutePatch(message.route)
        }
    }
}

@Composable
private fun CardBody(message: RoomCardMessage) {
    // Two lines of the largest body style are always reserved, so a shorter greeting moves nothing.
    val reserved = with(LocalDensity.current) { (RoomType.note.lineHeight * CARD_BODY_LINES).toDp() }
    Box(modifier = Modifier.fillMaxWidth().heightIn(min = reserved)) {
        FadingText(targetState = message) { shown ->
            val calm = shown is RoomCardMessage.Greeting || shown is RoomCardMessage.CameraOff
            Text(
                text = shown.body,
                style = if (calm) RoomType.greeting else RoomType.note,
                color = if (calm) FeltInkMuted else FeltInk,
                // The camera-off notice is for setup and may take more room; everything else fits two lines.
                maxLines = if (shown is RoomCardMessage.CameraOff) Int.MAX_VALUE else CARD_BODY_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CardHeader(label: String?, writing: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = CARD_HEADER_MIN_HEIGHT),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FadingText(targetState = label) { shown ->
            Text(text = shown.orEmpty(), style = RoomType.label, color = FeltInkMuted, maxLines = 1)
        }
        AnimatedVisibility(visible = writing, enter = fadeIn(tween(FELT_TEXT_FADE_MILLIS)), exit = fadeOut(tween(FELT_TEXT_FADE_MILLIS))) {
            WritingIndicator(afterLabel = label != null)
        }
    }
}

/** " · (pulsing gold dot) Writing..." after the label, on the same line, read as "Writing a note". */
@Composable
private fun WritingIndicator(afterLabel: Boolean) {
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = WRITING_DESCRIPTION },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (afterLabel) Text(text = " \u00B7", style = RoomType.label, color = FeltInkMuted, maxLines = 1)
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

/** What the card says now (room and photo frame alike); re-evaluated every minute. */
@Composable
internal fun currentRoomCardMessage(state: KioskUiState, cameraAccess: CameraAccess): RoomCardMessage {
    val now = rememberCurrentMinute().atZone(ZoneId.systemDefault())
    return roomCardMessageFor(cameraAccess, state.familyMessage, state.lastSent, now)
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
