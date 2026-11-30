package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.people.DONE_LABEL
import com.anohini.letter.family.people.DRAW_AGAIN_LABEL
import com.anohini.letter.family.people.FACE_CAPTION
import com.anohini.letter.family.people.MAX_FACE_EDGE_PX
import com.anohini.letter.family.people.PORTRAIT_CAPTION
import com.anohini.letter.family.people.PORTRAIT_FAILED_TEXT
import com.anohini.letter.family.people.PersonCard
import com.anohini.letter.family.people.drawingPersonText
import com.anohini.letter.family.people.personCardLine
import com.anohini.letter.family.people.personCardNote
import com.anohini.letter.family.people.personFaceLabel
import com.anohini.letter.family.people.personPortraitLabel
import com.anohini.letter.family.people.removePersonBody
import com.anohini.letter.family.people.removePersonFailedText
import com.anohini.letter.family.people.removePersonLabel
import com.anohini.letter.family.people.removePersonQuestion
import com.anohini.letter.family.pictures.PORTRAIT_EDGE_PX

/** What a person's card can ask for (the person is known to the caller). */
class PersonCardCallbacks(
    val onDrawAgain: () -> Unit,
    val onRemove: () -> Unit,
    val onDone: () -> Unit
)

/**
 * A person's card (owner, 2026-11-30: one card on every app), in the people sheet: the name;
 * the stored photo and Ano's picture side by side, captioned, gold-stitched and without any
 * route patch; the red "Remove <Name>" under the photo (asks first) and "Draw again" under the
 * picture (off while drawing); what Ano and the terminal do with them; the small note; and
 * the gold "Done". iOS: `PersonCardView.swift`.
 */
@Composable
fun ColumnScope.PersonCardContent(home: Home, card: PersonCard, callbacks: PersonCardCallbacks) {
    var asking by rememberSaveable(card.person.id) { mutableStateOf(false) }
    val name = card.person.name
    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(name, style = FeltType.sheetTitle, color = Palette.ink, modifier = Modifier.asHeading())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
            CardColumn(FACE_CAPTION, Modifier.weight(1f)) {
                CardTile(personFaceLabel(name)) { CroppedJpeg("card-face-${card.person.id}", card.person.face, MAX_FACE_EDGE_PX / 2) }
                PaperPill(removePersonLabel(name), onClick = { asking = true }, enabled = card.canRemove, color = Palette.notice, minHeight = 46.dp)
            }
            CardColumn(PORTRAIT_CAPTION, Modifier.weight(1f)) {
                CardTile(portraitLabel(card)) { PortraitTileContent(card) }
                PaperPill(DRAW_AGAIN_LABEL, onClick = callbacks.onDrawAgain, enabled = card.canDrawAgain, minHeight = 46.dp)
            }
        }
        Text(personCardLine(name, home.label), style = FeltType.sheetLine, color = Palette.ink)
        Text(personCardNote(name, home.label), style = FeltType.note, color = Palette.inkQuiet)
        if (card.removeFailed) Text(removePersonFailedText(name), style = FeltType.quiet, color = Palette.ink)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        GoldPill(DONE_LABEL, onClick = callbacks.onDone)
    }
    if (asking) {
        FamilyDialog(
            title = removePersonQuestion(name),
            actions = listOf(
                FeltDialogAction(KEEP_LABEL, { asking = false }),
                FeltDialogAction(REMOVE_LABEL, { asking = false; callbacks.onRemove() }, main = true)
            ),
            onDismiss = { asking = false }
        ) {
            DialogBody(removePersonBody(name, home.label))
        }
    }
}

/** A caption over a tile and its button, centred. */
@Composable
private fun CardColumn(caption: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(caption, style = FeltType.label, color = Palette.inkQuiet)
        content()
    }
}

/** A square tile of at most 160 dp, gold-stitched, with no badge. */
@Composable
private fun CardTile(label: String, content: @Composable () -> Unit) {
    GoldStitchedTile(
        modifier = Modifier
            .widthIn(max = 160.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clearAndSetSemantics { contentDescription = label }
    ) { content() }
}

private fun portraitLabel(card: PersonCard): String = when {
    card.isDrawing -> drawingPersonText(card.person.name)
    card.drawFailed -> PORTRAIT_FAILED_TEXT
    card.portrait != null -> personPortraitLabel(card.person.name)
    else -> PORTRAIT_CAPTION
}

/** Ano's picture; while drawing, a cloud ring and "Ano is drawing <Name>..."; after this phone's last drawing failed, why. */
@Composable
private fun PortraitTileContent(card: PersonCard) {
    val portrait = card.portrait
    when {
        card.isDrawing -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            CircularProgressIndicator(color = Palette.thread(CaptionSource.IN_CLOUD), strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            Text(drawingPersonText(card.person.name), style = FeltType.quiet, color = Palette.inkQuiet, textAlign = TextAlign.Center)
        }
        card.drawFailed -> Text(PORTRAIT_FAILED_TEXT, style = FeltType.quiet, color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(12.dp))
        portrait != null -> CroppedJpeg("card-portrait-${card.person.id}", portrait.jpeg, PORTRAIT_EDGE_PX / 2)
        else -> LineIconView(LineIcon.PHOTO, Palette.warmGold, 36.dp)
    }
}
