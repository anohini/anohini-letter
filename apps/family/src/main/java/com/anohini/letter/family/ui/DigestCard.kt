package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.SectionLabel
import com.anohini.letter.designsystem.SourceBadge
import com.anohini.letter.family.DigestCardState
import com.anohini.letter.family.digestSourceLine

const val DIGEST_INTRO_TEXT =
    "A short summary of this week's rhythm, written in the cloud. Only the text notes are sent."

/** "This week": the weekly digest, written in the cloud from caption text (silver badge). */
@Composable
fun DigestCard(state: DigestCardState, onWrite: () -> Unit, onRetry: () -> Unit) {
    LetterCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(text = "This week", color = AnohiniColors.DeepIndigo)
                if (state is DigestCardState.Ready) SourceBadge(ProcessingSource.IN_CLOUD)
            }
            DigestBody(state, onWrite, onRetry)
        }
    }
}

@Composable
private fun DigestBody(state: DigestCardState, onWrite: () -> Unit, onRetry: () -> Unit) {
    when (state) {
        DigestCardState.Loading -> MutedLine("Loading this week's summary...")
        is DigestCardState.Ready -> {
            Text(state.digest.summaryText, style = MaterialTheme.typography.bodyLarge, color = AnohiniColors.DeepIndigo)
            MutedLine(digestSourceLine(state.digest.captionCount))
        }
        is DigestCardState.CanWrite -> {
            MutedLine(DIGEST_INTRO_TEXT)
            state.message?.let { BodyLine(it) }
            OutlinedButton(onClick = onWrite, modifier = Modifier.fillMaxWidth()) {
                Text("Write this week's summary")
            }
        }
        DigestCardState.Writing -> Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AnohiniColors.SoftSilver)
            MutedLine("Writing in the cloud...")
        }
        is DigestCardState.LoadFailed -> {
            BodyLine(state.message)
            OutlinedButton(onClick = onRetry) { Text("Try again") }
        }
    }
}

@Composable
private fun MutedLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.InkMuted)
}

@Composable
private fun BodyLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.DeepIndigo)
}
