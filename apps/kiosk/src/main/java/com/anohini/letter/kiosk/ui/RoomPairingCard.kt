package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.household.PairingCode

private val PAIRING_CORNER = 24.dp
private val PAIRING_ELEVATION = 8.dp
private val PAIRING_PADDING_HORIZONTAL = 24.dp
private val PAIRING_PADDING_VERTICAL = 16.dp

/**
 * The pairing prompt in the room, cut from the same stitched felt as the note: a small
 * title, the code in large Deep Indigo digits (a new code cross-fades in, the card keeps
 * its size), Done as a felt pill when [onDone] is set ("Pair another phone"), and the
 * hint. Scrolls inside itself if the wall above Ano is too short.
 */
@Composable
internal fun RoomPairingCard(code: PairingCode, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null) {
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(PAIRING_CORNER),
        elevation = PAIRING_ELEVATION,
        stitched = true,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PAIRING_PADDING_HORIZONTAL, vertical = PAIRING_PADDING_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = if (onDone == null) "Pair a family phone" else "Pair another phone", style = RoomType.label, color = FeltInkMuted)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FadingText(targetState = code.displayText, modifier = Modifier.weight(1f)) { text ->
                    Text(
                        text = text,
                        style = RoomType.pairingCode,
                        color = FeltInk,
                        maxLines = 1,
                        modifier = Modifier.semantics { contentDescription = "Pairing code ${text.filter { it.isDigit() }.toList().joinToString(" ")}" }
                    )
                }
                onDone?.let { FeltPillButton(label = "Done", onClick = it) }
            }
            Text(
                text = "Enter this code in the Anohini Letter app. It changes every 10 minutes.",
                style = RoomType.body,
                color = FeltInkMuted
            )
        }
    }
}
