package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.FeltInkMuted

private val COLUMN_GAP = 16.dp
private val TILE_TO_BUTTON_GAP = 8.dp

/**
 * The person card (owner, 2026-11-30; board TerminalPerson), after "Add a person" and when a
 * person is tapped in People: their name, then two tiles side by side, each with its caption
 * above: "Photo" (the stored face photo) with "Forget <Name>" under it ([onForget], which asks
 * first), and "Ano's picture" (the portrait; a spinner while Ano draws, a calm line if it did
 * not work) with "Draw again" under it; one line, "Done" at the bottom right, and the small
 * line. No route badge anywhere on this card. [name] is the one tapped or just added; the card
 * follows the person in [menu]'s state as they change.
 */
@Composable
internal fun PersonCard(name: String, menu: FaceMenu, onForget: () -> Unit, onDismiss: () -> Unit) {
    val state = menu.state
    val person = state.find(name)
    val shown = person?.name ?: name
    val buttons = personCardButtons(person, state)
    FeltDialog(title = shown, onDismiss = onDismiss, actions = emptyList(), wide = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP, Alignment.CenterHorizontally)
        ) {
            TileColumn(caption = PHOTO_CAPTION, modifier = Modifier.weight(1f, fill = false)) {
                PhotoTile(person, menu, Modifier.fillMaxWidth())
                FeltPillButton(label = forgetLabel(shown), onClick = onForget, enabled = buttons.forget, modifier = Modifier.fillMaxWidth())
            }
            TileColumn(caption = PORTRAIT_CAPTION, modifier = Modifier.weight(1f, fill = false)) {
                PortraitTileView(shown, person, state.canDraw, menu, Modifier.fillMaxWidth())
                FeltPillButton(
                    label = DRAW_AGAIN_LABEL,
                    onClick = { menu.onDrawAgain(shown) },
                    enabled = buttons.drawAgain,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        FeltBodyText(personCardLine(shown, person?.namedInNotes == true))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            FeltPillButton(label = DONE_LABEL, onClick = onDismiss, emphasized = true)
        }
        SmallNote(personCardNote(shown))
    }
}

/** One tile column: the small caption, then [content] (the tile and its button), centred, at most a tile wide. */
@Composable
private fun TileColumn(caption: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.widthIn(max = PERSON_TILE_MAX),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TILE_TO_BUTTON_GAP)
    ) {
        Text(text = caption, style = RoomType.smallPill, color = FeltInkMuted)
        content()
    }
}

/** A small muted line under a felt dialog's buttons (the consent and person card notes). */
@Composable
internal fun SmallNote(text: String) {
    Text(text = text, style = RoomType.menuSmall, color = FeltInkMuted)
}
