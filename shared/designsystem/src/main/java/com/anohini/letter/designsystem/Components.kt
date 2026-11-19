package com.anohini.letter.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

/** Inner margin of a [LetterCard]: generous, like a letter's margins. */
private val CARD_PADDING = 20.dp
private val HAIRLINE = 1.dp

/**
 * A sheet of letter paper: the base card for both apps. Flat like the logo (no shadow),
 * small geometric corners, and an optional 1 dp hairline instead of elevation.
 * Paper, ink, and hairline follow the theme, so the card turns indigo at kiosk night.
 */
@Composable
fun LetterCard(
    modifier: Modifier = Modifier,
    bordered: Boolean = true,
    content: @Composable () -> Unit
) {
    val brand = MaterialTheme.brand
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = BrandShapes.Surface,
        color = brand.paper,
        contentColor = brand.ink,
        border = if (bordered) BorderStroke(HAIRLINE, brand.hairline) else null
    ) {
        Column(modifier = Modifier.padding(CARD_PADDING)) { content() }
    }
}

/**
 * Small section label in the brand's voice: uppercase with wide letter spacing, like
 * "ANOHINI / VISUAL IDENTITY". For short labels only; never for body text or captions.
 */
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge,
    color: Color = MaterialTheme.brand.inkMuted
) {
    Text(
        text = sectionLabelText(text),
        style = style.copy(letterSpacing = CapsLetterSpacing),
        color = color,
        modifier = modifier
    )
}

/** How a [SectionLabel] shows its text. Locale-independent so "Notice" never becomes "NOTİCE". */
fun sectionLabelText(text: String): String = text.uppercase(Locale.ROOT)

/**
 * One line of the family's timeline: a caption written by the home terminal.
 * Time, caption text, and the processing-source badge (transparency by design).
 * [maxLines] limits a compact card (the text then ends with an ellipsis).
 */
@Composable
fun CaptionRow(
    timeLabel: String,
    text: String,
    source: ProcessingSource,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE
) {
    LetterCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(text = timeLabel)
            SourceBadge(source)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.brand.ink,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

/** Small gold dot shown on the kiosk at the moment a caption is written. */
@Composable
fun CaptionPulseDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(AnohiniColors.WarmGold)
            .padding(6.dp)
    )
}
