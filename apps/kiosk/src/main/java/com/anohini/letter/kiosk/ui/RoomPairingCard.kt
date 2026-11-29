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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltInkMuted
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.kiosk.household.PairingCode

private val PAIRING_CORNER = 24.dp
private val PAIRING_ELEVATION = 8.dp
private val PAIRING_DONE_GAP = PAIRING_DONE_GAP_DP.dp

/** The hint, one short sentence per line. */
const val PAIRING_HINT = "Enter it in the family app.\nNew code every 10 minutes."

/** Above the small Done pill the hint is the first sentence only, on one line. */
const val PAIRING_HINT_SHORT = "Enter it in the family app."

/**
 * The pairing prompt in the room, cut from the same stitched felt as the words card and
 * compact, so it fits between the clock and the wall frame: one row with the hint at the
 * end in its own width, in at most [PAIRING_HINT_LINES] small lines, and the code at the
 * start in the room clock's embroidered digits ([EmbroideredCode]), as large as the rest
 * of the row allows, up to [PAIRING_CODE_MAX_GLYPH_HEIGHT_DP] canvases (a new code
 * cross-fades in, the card keeps its size). When [onDone] is set ("Pair another phone")
 * the hint is the short sentence and Done is a small felt pill under it, at the end. The
 * small title shows above the row only when the card still fits with it
 * ([pairingTitleFits]). It scrolls inside itself only on a wall far shorter than a phone's.
 */
@Composable
internal fun RoomPairingCard(code: PairingCode, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier) {
        val withTitle = pairingTitleFits(maxHeight.value, withDone = onDone != null, fontScale = fontScale)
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
        // Unweighted, the hint is measured first at its own width; the code takes the rest.
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val glyphHeight = codeGlyphHeight(code.displayText, maxWidth.value, PAIRING_CODE_MAX_GLYPH_HEIGHT_DP).dp
            FadingText(targetState = code.displayText) { text -> EmbroideredCode(code = text, glyphHeight = glyphHeight) }
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(PAIRING_DONE_GAP)
        ) {
            Text(
                text = if (onDone == null) PAIRING_HINT else PAIRING_HINT_SHORT,
                style = RoomType.pairingHint,
                color = FeltInkMuted,
                textAlign = TextAlign.End,
                maxLines = PAIRING_HINT_LINES,
                overflow = TextOverflow.Ellipsis
            )
            onDone?.let { FeltPillButton(label = "Done", onClick = it, small = true) }
        }
    }
}
