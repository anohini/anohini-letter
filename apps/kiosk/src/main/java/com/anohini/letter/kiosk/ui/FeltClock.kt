package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.R
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Short weekday and month, as on the stitched-clock design: "Thu, Nov 20". */
val ROOM_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

/**
 * The room's clock at the top-left: HH:mm embroidered in Deep Indigo thread (one image per
 * glyph, fixed advance, [glyphHeight] tall) with the date under it, both left-aligned,
 * and on the date's line the route patch of the last note ([route], [DateWithRoutePatch]),
 * its right edge at the stitched digits' right edge. The stitched digits (not their
 * transparent canvases) line up with the date's left edge and, at [topAlignTo] below the
 * block's top, with the top of the menu button's felt. Refreshed at the top of every
 * minute; its size never changes.
 */
@Composable
internal fun FeltClockBlock(glyphHeight: Dp, topAlignTo: Dp, route: NoteRoute, modifier: Modifier = Modifier) {
    val now = rememberCurrentMinute()
    val capTop = glyphHeight * GLYPH_CAP_TOP / GLYPH_CANVAS_HEIGHT
    Column(
        // Offsets only shift the drawing; the block's layout size stays the same.
        modifier = modifier.offset(x = -(glyphHeight * GLYPH_LEFT_INSET / GLYPH_CANVAS_HEIGHT), y = topAlignTo - capTop),
        horizontalAlignment = Alignment.Start
    ) {
        EmbroideredTime(glyphs = clockGlyphs(now.toLocalTime()), text = now.format(CLOCK_FORMAT), glyphHeight = glyphHeight)
        DateWithRoutePatch(
            date = now.format(ROOM_DATE_FORMAT),
            route = route,
            digitsEnd = clockDigitsWidth(glyphHeight.value).dp,
            modifier = Modifier.offset(x = glyphHeight * GLYPH_LEFT_INSET / GLYPH_CANVAS_HEIGHT)
        )
    }
}

/**
 * The date, and beside it the route patch of the last note ([LastNoteRoutePatch]) where
 * [datePatchPlacement] puts it: vertically centred on the date's line, ending at
 * [digitsEnd] from the date's start. The line keeps the date's height (the patch may
 * reach a little above and below it), and the patch's slot is laid out even before the
 * first note, so nothing moves when it appears.
 */
@Composable
private fun DateWithRoutePatch(date: String, route: NoteRoute, digitsEnd: Dp, modifier: Modifier = Modifier) {
    Layout(
        content = {
            Text(text = date, style = RoomType.date, color = AnohiniColors.DeepIndigo)
            LastNoteRoutePatch(route)
        },
        modifier = modifier
    ) { measurables, constraints ->
        val text = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val lineHeight = minOf(text.height, RoomType.date.lineHeight.roundToPx())
        val patch = datePatchPlacement(text.width.toDp().value, lineHeight.toDp().value, digitsEnd.value)
        val slot = measurables[1].measure(Constraints.fixed(patch.width.dp.roundToPx(), patch.height.dp.roundToPx()))
        val start = patch.start.dp.roundToPx()
        val width = maxOf(text.width, start + slot.width).coerceAtMost(constraints.maxWidth)
        layout(width, text.height) {
            text.place(0, 0)
            slot.place(start, (lineHeight - slot.height) / 2)
        }
    }
}

@Composable
private fun EmbroideredTime(glyphs: List<ClockGlyph>, text: String, glyphHeight: Dp) {
    // Read as one piece of text ("10:42"), not as five images.
    Row(modifier = Modifier.clearAndSetSemantics { contentDescription = "Time $text" }) {
        glyphs.forEach { glyph ->
            Image(
                bitmap = ImageBitmap.imageResource(glyph.drawable()),
                contentDescription = null,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.size(width = glyphHeight * glyph.advance / GLYPH_CANVAS_HEIGHT, height = glyphHeight)
            )
        }
    }
}

private fun ClockGlyph.drawable(): Int =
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
