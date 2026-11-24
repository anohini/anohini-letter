package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.household.PairingCode

private val PAIRING_CORNER = 24.dp
private val PAIRING_ELEVATION = 8.dp

/** The Done pill is narrowed so the code and the hint keep their room in the one row. */
private val PAIRING_DONE_PADDING_HORIZONTAL = 12.dp

/** The hint, one short sentence per line. */
const val PAIRING_HINT = "Enter it in the family app.\nNew code every 10 minutes."

/** Beside the Done pill a phone-wide row has room for the first sentence only (on two lines). */
const val PAIRING_HINT_SHORT = "Enter it in the family app."

/**
 * The pairing prompt in the room, cut from the same stitched felt as the words card and
 * compact, so it fits between the clock and the wall frame: one row with the code in
 * large Deep Indigo digits at the start (a new code cross-fades in, the card keeps its
 * size), the hint at the end in at most [PAIRING_HINT_LINES] small lines, and Done as a
 * felt pill when [onDone] is set ("Pair another phone"). The small title shows above the
 * row only when the card still fits with it ([pairingTitleFits]). It scrolls inside itself
 * only on a wall far shorter than a phone's.
 */
@Composable
internal fun RoomPairingCard(code: PairingCode, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier) {
        val withTitle = pairingTitleFits(maxHeight.value, fontScale)
        FeltPatch(
            felt = Felt.IVORY,
            shape = FeltShape(PAIRING_CORNER),
            elevation = PAIRING_ELEVATION,
            stitched = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PAIRING_PADDING_HORIZONTAL_DP.dp, vertical = PAIRING_PADDING_VERTICAL_DP.dp),
                verticalArrangement = Arrangement.spacedBy(PAIRING_TITLE_GAP_DP.dp)
            ) {
                if (withTitle) {
                    Text(text = if (onDone == null) "Pair a family phone" else "Pair another phone", style = RoomType.label, color = FeltInkMuted, maxLines = 1)
                }
                PairingRow(code = code, onDone = onDone)
            }
        }
    }
}

@Composable
private fun PairingRow(code: PairingCode, onDone: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PAIRING_ROW_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FadingText(targetState = code.displayText) { text ->
            Text(
                text = text,
                style = RoomType.pairingCode,
                color = FeltInk,
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "Pairing code ${text.filter { it.isDigit() }.toList().joinToString(" ")}" }
            )
        }
        Text(
            text = if (onDone == null) PAIRING_HINT else PAIRING_HINT_SHORT,
            style = RoomType.pairingHint,
            color = FeltInkMuted,
            textAlign = TextAlign.End,
            maxLines = PAIRING_HINT_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        onDone?.let { FeltPillButton(label = "Done", onClick = it, horizontalPadding = PAIRING_DONE_PADDING_HORIZONTAL) }
    }
}
