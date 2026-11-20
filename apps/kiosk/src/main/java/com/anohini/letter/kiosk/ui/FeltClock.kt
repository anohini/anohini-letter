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
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.R
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Short weekday and month, as on the stitched-clock design: "Thu, Nov 20". */
val ROOM_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

/**
 * The room's clock at the top-left: HH:mm embroidered in Deep Indigo thread (one image per
 * glyph, fixed advance, [glyphHeight] tall) with the date under it, both left-aligned.
 * The stitched digits (not their transparent canvases) line up with the date's left edge
 * and, at [topAlignTo] below the block's top, with the top of the menu button's felt.
 * Refreshed at the top of every minute; its size never changes.
 */
@Composable
internal fun FeltClockBlock(glyphHeight: Dp, topAlignTo: Dp, modifier: Modifier = Modifier) {
    val now = rememberCurrentMinute()
    val capTop = glyphHeight * GLYPH_CAP_TOP / GLYPH_CANVAS_HEIGHT
    Column(
        // Offsets only shift the drawing; the block's layout size stays the same.
        modifier = modifier.offset(x = -(glyphHeight * GLYPH_LEFT_INSET / GLYPH_CANVAS_HEIGHT), y = topAlignTo - capTop),
        horizontalAlignment = Alignment.Start
    ) {
        EmbroideredTime(glyphs = clockGlyphs(now.toLocalTime()), text = now.format(CLOCK_FORMAT), glyphHeight = glyphHeight)
        Text(
            text = now.format(ROOM_DATE_FORMAT),
            style = RoomType.date,
            color = AnohiniColors.DeepIndigo,
            modifier = Modifier.offset(x = glyphHeight * GLYPH_LEFT_INSET / GLYPH_CANVAS_HEIGHT)
        )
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
