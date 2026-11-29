package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.routeThreadColor
import com.anohini.letter.family.DigestCardState
import com.anohini.letter.family.digestWeekLabel
import java.time.ZoneId

const val WRITE_DIGEST_LABEL = "Sum up this week"

/** The cloud's thread: the digest's stitch, patch and progress ring. */
private val CloudThread = routeThreadColor(ProcessingSource.IN_CLOUD)

private val PROGRESS_SIZE = 20.dp
private val PROGRESS_STROKE = 2.dp

/**
 * The weekly digest, in the "All notes" fold: written in the cloud from caption text, so it
 * always carries the silver "On cloud" patch and is stitched in silver thread. Once written,
 * its week stands in the corner like a letter's date; no heading.
 */
@Composable
fun DigestCard(state: DigestCardState, onWrite: () -> Unit, onRetry: () -> Unit) {
    LetterFeltCard(stitchColor = if (state is DigestCardState.Ready) CloudThread else AnohiniColors.WarmGold) {
        when (state) {
            DigestCardState.Loading -> ProgressRing()
            is DigestCardState.Ready -> WrittenDigest(state)
            is DigestCardState.CanWrite -> {
                state.message?.let { BodyLine(it) }
                PillWithCloudPatch { LetterPillButton(label = WRITE_DIGEST_LABEL, onClick = onWrite) }
            }
            DigestCardState.Writing -> PillWithCloudPatch {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing()
                    QuietText("Writing...")
                }
            }
            is DigestCardState.LoadFailed -> {
                BodyLine(state.message)
                LetterPillButton(label = "Try again", onClick = onRetry)
            }
        }
    }
}

@Composable
private fun WrittenDigest(state: DigestCardState.Ready) {
    val zone = remember { ZoneId.systemDefault() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotePatch(ProcessingSource.IN_CLOUD)
        Text(
            text = digestWeekLabel(state.digest.weekStartMillis, zone),
            style = MaterialTheme.typography.labelMedium,
            color = LetterInkQuiet
        )
    }
    Text(state.digest.summaryText, style = MaterialTheme.typography.bodyLarge, color = LetterInk)
}

/** The action (or its progress) with the silver patch beside it: this is written in the cloud. */
@Composable
private fun PillWithCloudPatch(action: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        action()
        NotePatch(ProcessingSource.IN_CLOUD)
    }
}

@Composable
private fun ProgressRing() {
    CircularProgressIndicator(modifier = Modifier.size(PROGRESS_SIZE), strokeWidth = PROGRESS_STROKE, color = CloudThread)
}

@Composable
private fun BodyLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LetterInk)
}
