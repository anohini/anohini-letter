package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.designsystem.routeThreadColor
import com.anohini.letter.family.timeline.timeLabel
import com.anohini.letter.family.timeline.toProcessingSource
import java.time.ZoneId

private val CHIP_CORNER = 18.dp
private val CHIP_ELEVATION = 2.dp
private val CHIP_PADDING_HORIZONTAL = 18.dp
private val CHIP_PADDING_VERTICAL = 14.dp
private val CHIP_GAP = 12.dp

/** Lines the dot up with the note's first line. */
private val DOT_TOP = 6.dp

/**
 * One note from home as a small felt chip: the time, the note, and a tiny dot in the route's
 * thread (the chip's stitch is in that thread too). Used for today's few moments and, in the
 * fold, for the rest of today's notes. TalkBack reads it as one piece: time, note, route.
 */
@Composable
fun MomentChip(entry: CaptionEntry, zone: ZoneId, modifier: Modifier = Modifier) {
    val source = entry.source.toProcessingSource()
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(CHIP_CORNER),
        elevation = CHIP_ELEVATION,
        stitched = true,
        stitchColor = routeThreadColor(source),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CHIP_PADDING_HORIZONTAL, vertical = CHIP_PADDING_VERTICAL),
            horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = timeLabel(entry.capturedAtMillis, zone),
                style = MaterialTheme.typography.labelMedium,
                color = LetterInkQuiet,
                modifier = Modifier.alignByBaseline()
            )
            Text(
                text = entry.text,
                style = MaterialTheme.typography.bodyMedium,
                color = LetterInk,
                modifier = Modifier.weight(1f).alignByBaseline()
            )
            RouteDot(source, Modifier.padding(top = DOT_TOP))
        }
    }
}
