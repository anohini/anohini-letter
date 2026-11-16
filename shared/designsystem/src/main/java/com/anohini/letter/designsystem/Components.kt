package com.anohini.letter.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Which side of the hybrid split produced a piece of text. Shown to the family, always. */
enum class ProcessingSource { ON_DEVICE, IN_CLOUD }

/**
 * Chip that discloses where processing happened.
 * Gold = on device (the sun, at home). Silver = cloud (the moon, far away).
 */
@Composable
fun SourceBadge(source: ProcessingSource, modifier: Modifier = Modifier) {
    val (label, bg) = when (source) {
        ProcessingSource.ON_DEVICE -> "On-device" to AnohiniColors.WarmGold
        ProcessingSource.IN_CLOUD -> "Cloud" to AnohiniColors.SoftSilver
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = AnohiniColors.DeepIndigo,
            fontWeight = FontWeight.Medium
        )
    }
}

/** A sheet of letter paper: the base card for both apps. */
@Composable
fun LetterCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AnohiniColors.PaperRaised),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

/**
 * One line of the family's timeline: a caption written by the home terminal.
 * Time, caption text, and the processing-source badge (transparency by design).
 */
@Composable
fun CaptionRow(
    timeLabel: String,
    text: String,
    source: ProcessingSource,
    modifier: Modifier = Modifier
) {
    LetterCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelLarge,
                color = AnohiniColors.InkMuted
            )
            SourceBadge(source)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/** Small gold dot shown on the kiosk at the moment a caption is written. */
@Composable
fun CaptionPulseDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(AnohiniColors.WarmGold)
            .padding(6.dp)
    )
}
