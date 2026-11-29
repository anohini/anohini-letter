package com.anohini.letter.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.digest.DigestCardState
import com.anohini.letter.family.digest.WRITE_DIGEST_LABEL
import com.anohini.letter.family.digest.digestWeekLabel
import java.time.ZoneId

const val DIGEST_WRITING_TEXT = "Writing..."
const val DIGEST_TRY_AGAIN_LABEL = "Try again"

/**
 * The weekly digest at the foot of a home's detail, on paper: its week ("Nov 23 – 29")
 * beside a small calendar, the text, and the silver "ON CLOUD" patch (it is written in the
 * cloud from the week's caption text). Before there is one: the offer to write it, with the
 * same patch. iOS: `DigestCard.swift`.
 */
@Composable
fun DigestCard(state: DigestCardState, onWrite: () -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val zone = remember { ZoneId.systemDefault() }
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shade(Shade(2.dp, 5.dp, 0.2f), shape)
            .clip(shape)
            .background(Palette.paperRaised)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (state) {
            DigestCardState.Loading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CloudRing() }
            is DigestCardState.Ready -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics(mergeDescendants = true) { }
                ) {
                    Icon(Icons.Outlined.DateRange, contentDescription = null, tint = Palette.inkQuiet, modifier = Modifier.size(16.dp))
                    Text(digestWeekLabel(state.digest.weekStartMillis, zone), style = FeltType.label, color = Palette.inkQuiet)
                }
                Text(state.digest.summaryText, style = FeltType.digest, color = Palette.ink)
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    RouteBadge(CaptionSource.IN_CLOUD, height = 20.dp)
                }
            }
            is DigestCardState.CanWrite -> {
                state.message?.let { Text(it, style = FeltType.moment, color = Palette.ink) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LetterPillButton(label = WRITE_DIGEST_LABEL, onClick = onWrite)
                    Spacer(Modifier.weight(1f))
                    RouteBadge(CaptionSource.IN_CLOUD, height = 20.dp)
                }
            }
            DigestCardState.Writing -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CloudRing()
                Text(DIGEST_WRITING_TEXT, style = FeltType.quiet, color = Palette.inkQuiet)
                Spacer(Modifier.weight(1f))
                RouteBadge(CaptionSource.IN_CLOUD, height = 20.dp)
            }
            is DigestCardState.LoadFailed -> {
                Text(state.message, style = FeltType.moment, color = Palette.ink)
                LetterPillButton(label = DIGEST_TRY_AGAIN_LABEL, onClick = onRetry)
            }
        }
    }
}

@Composable
private fun CloudRing() {
    CircularProgressIndicator(color = Palette.thread(CaptionSource.IN_CLOUD), strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
}
