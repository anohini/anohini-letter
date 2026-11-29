package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.R
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Short weekday and month, as on the stitched-clock design: "Thu, Nov 20". */
val ROOM_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

/** The digits re-dyed in Soft Silver thread at night ([threadRecolorMatrix]); made on first use. */
private val NIGHT_THREAD_FILTER: ColorFilter by lazy {
    ColorFilter.colorMatrix(ColorMatrix(threadRecolorMatrix(ROOM_CLOCK_NIGHT_THREAD)))
}

/**
 * The room's clock at the top-left: HH:mm embroidered in Deep Indigo thread by day and in
 * Soft Silver thread at night (the same images re-dyed, stitch shading kept; the date
 * turns Soft Silver too, [roomDateColor]), one image per glyph, fixed advance,
 * [glyphHeight] tall, with the date under it, both left-aligned, and on the date's line
 * the route patch of the last note ([route], [DateWithRoutePatch]),
 * its right edge at the stitched digits' right edge. The stitched digits (not their
 * transparent canvases) line up with the date's left edge and, at [topAlignTo] below the
 * block's top, with the top of the menu button's felt. Refreshed at the top of every
 * minute; its size never changes. Debug builds can set it to 7:05 ([LocalRoomClock]).
 */
@Composable
internal fun FeltClockBlock(glyphHeight: Dp, topAlignTo: Dp, route: NoteRoute, modifier: Modifier = Modifier) {
    val now = rememberCurrentMinute(LocalRoomClock.current)
    val night = MaterialTheme.brand.isNight
    val capTop = glyphHeight * GLYPH_CAP_TOP / GLYPH_CANVAS_HEIGHT
    Column(
        // Offsets only shift the drawing; the block's layout size stays the same.
        modifier = modifier.offset(x = -(glyphHeight * GLYPH_LEFT_INSET / GLYPH_CANVAS_HEIGHT), y = topAlignTo - capTop),
        horizontalAlignment = Alignment.Start
    ) {
        EmbroideredTime(
            glyphs = clockGlyphs(now.toLocalTime()),
            text = now.format(CLOCK_FORMAT),
            glyphHeight = glyphHeight,
            threadFilter = if (night) NIGHT_THREAD_FILTER else null
        )
        DateWithRoutePatch(
            date = now.format(ROOM_DATE_FORMAT),
            dateColor = roomDateColor(night),
            route = route,
            // The date line sits right under the digits' canvases.
            digits = ClockDigits(end = clockDigitsWidth(glyphHeight.value), bottom = -clockDigitsBottomInset(glyphHeight.value)),
            modifier = Modifier.offset(x = glyphHeight * GLYPH_LEFT_INSET / GLYPH_CANVAS_HEIGHT)
        )
    }
}

/**
 * The date, and beside it the route badge of the last note ([LastNoteRoutePatch]) where
 * [datePatchPlacement] puts it: centred on the middle of the date's capitals (its first
 * baseline minus half the font's cap height, [ROOM_FONT_CAP_HEIGHT_EM]), ending at the
 * stitched [digits]' right edge and clear of them. The line keeps the date's size (the
 * badge may reach a little above it), and the badge's slot is laid out even before the
 * first note, so nothing moves when it appears.
 */
@Composable
private fun DateWithRoutePatch(
    date: String,
    dateColor: Color,
    route: NoteRoute,
    digits: ClockDigits,
    modifier: Modifier = Modifier
) {
    Layout(
        content = {
            Text(text = date, style = RoomType.date, color = dateColor)
            LastNoteRoutePatch(route)
        },
        modifier = modifier
    ) { measurables, constraints ->
        val text = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val lineHeight = minOf(text.height, RoomType.date.lineHeight.roundToPx())
        val baseline = text[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: lineHeight
        val metrics = DateLineMetrics(
            width = text.width.toDp().value,
            lineHeight = lineHeight.toDp().value,
            baseline = baseline.toDp().value,
            capHeight = RoomType.date.fontSize.toDp().value * ROOM_FONT_CAP_HEIGHT_EM
        )
        val patch = datePatchPlacement(metrics, digits)
        val slot = measurables[1].measure(Constraints.fixed(patch.width.dp.roundToPx(), patch.height.dp.roundToPx()))
        val start = patch.start.dp.roundToPx()
        val width = maxOf(text.width, start + slot.width).coerceAtMost(constraints.maxWidth)
        layout(width, text.height) {
            text.place(0, 0)
            slot.place(start, patch.top.dp.roundToPx())
        }
    }
}

/** The stitched HH:mm; [threadFilter] re-dyes the thread (null keeps the images' Deep Indigo). */
@Composable
private fun EmbroideredTime(glyphs: List<ClockGlyph>, text: String, glyphHeight: Dp, threadFilter: ColorFilter?) {
    // Read as one piece of text ("10:42"), not as five images.
    Row(modifier = Modifier.clearAndSetSemantics { contentDescription = "Time $text" }) {
        glyphs.forEach { glyph ->
            Image(
                bitmap = ImageBitmap.imageResource(glyph.drawable()),
                contentDescription = null,
                colorFilter = threadFilter,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.size(width = glyphHeight * glyph.advance / GLYPH_CANVAS_HEIGHT, height = glyphHeight)
            )
        }
    }
}

/** The glyph's embroidered image (the room clock and the pairing code, [EmbroideredCode]). */
internal fun ClockGlyph.drawable(): Int =
    when (this) {
        ClockGlyph.D0 -> R.drawable.felt_digit_0
        ClockGlyph.D1 -> R.drawable.felt_digit_1
        ClockGlyph.D2 -> R.drawable.felt_digit_2
        ClockGlyph.D3 -> R.drawable.felt_digit_3
        ClockGlyph.D4 -> R.drawable.felt_digit_4
        ClockGlyph.D5 -> R.drawable.felt_digit_5
        ClockGlyph.D6 -> R.drawable.felt_digit_6
        ClockGlyph.D7 -> R.drawable.felt_digit_7
        ClockGlyph.D8 -> R.drawable.felt_digit_8
        ClockGlyph.D9 -> R.drawable.felt_digit_9
        ClockGlyph.COLON -> R.drawable.felt_digit_colon
    }
