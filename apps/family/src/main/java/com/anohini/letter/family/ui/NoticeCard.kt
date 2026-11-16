package com.anohini.letter.family.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.family.notices.noticeTimeLabel
import java.time.ZoneId

/**
 * A notice from home (MVP: late wake-up). The design system reserves the Notice
 * color for these: it marks the card's edge and label only; the message stays ink.
 */
@Composable
fun NoticeCard(notice: AnomalyNotice, nowMillis: Long, zone: ZoneId, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AnohiniColors.PaperRaised),
        border = BorderStroke(1.5.dp, AnohiniColors.Notice),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Notice  ·  ${noticeTimeLabel(notice.detectedAtMillis, nowMillis, zone)}",
                style = MaterialTheme.typography.labelLarge,
                color = AnohiniColors.Notice,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = notice.message,
                style = MaterialTheme.typography.bodyLarge,
                color = AnohiniColors.DeepIndigo
            )
        }
    }
}
