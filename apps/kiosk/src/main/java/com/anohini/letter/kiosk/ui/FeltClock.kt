package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.R
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Short weekday and month, as on the stitched-clock design: "Thu, Nov 20". */
val ROOM_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

/**
 * The room's clock: HH:mm embroidered in Deep Indigo thread (one image per glyph, fixed
 * advance, [glyphHeight] tall), the date centred under it, and the gold "Writing a note"
 * dot under that while a caption is written. Refreshed at the top of every minute.
 */
@Composable
internal fun FeltClockBlock(glyphHeight: Dp, isCaptioning: Boolean, modifier: Modifier = Modifier) {
    val now = rememberCurrentMinute()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        EmbroideredTime(glyphs = clockGlyphs(now.toLocalTime()), text = now.format(CLOCK_FORMAT), glyphHeight = glyphHeight)
        Text(
            text = now.format(ROOM_DATE_FORMAT),
            style = RoomType.date,
            color = AnohiniColors.DeepIndigo,
            textAlign = TextAlign.Center
        )
        // The camera never hides what it is doing: the dot lights while a caption is written.
        if (isCaptioning) CaptioningIndicator(onPhoto = false)
    }
}

@Composable
private fun EmbroideredTime(glyphs: List<ClockGlyph>, text: String, glyphHeight: Dp) {
    // Read as one piece of text ("10:42"), not as five images.
    Row(modifier = Modifier.clearAndSetSemantics { contentDescription = text }) {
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
