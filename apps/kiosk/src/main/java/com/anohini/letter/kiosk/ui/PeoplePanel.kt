package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltInk
import com.anohini.letter.designsystem.FeltInkMuted
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.kiosk.people.HomePerson

// The same felt card as the face dialogs (the shared felt dialog's sizes).
private val PANEL_CORNER = 24.dp
private val PANEL_ELEVATION = 12.dp
private val PANEL_MAX_WIDTH = 480.dp
private val PANEL_PADDING = 24.dp
private val PANEL_GAP = 16.dp

private val PATCH_HEIGHT = 64.dp
private val PATCH_ELEVATION = 2.dp
private val PATCH_GAP = 10.dp

/** The round picture inside the patch's stitch (the board's 48 dp). */
private val PICTURE_INSET = 8.dp
private val PICTURE_SIZE = 48.dp
private val PATCH_SPINNER = 24.dp

/**
 * Menu "People" (board TerminalPeople): a felt card with few words and no heading. The home's
 * people as felt name patches, each with their round picture (the portrait; the face crop
 * until there is one; a small spinner while Ano draws them) and name; tapping one opens their
 * card ([onOpen]). Then the one line [PEOPLE_NOTE] and the "Add a person" pill ([onAdd]).
 * With nobody yet, just the line and the pill. Tapping outside or Back calls [onDismiss].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeoplePanel(menu: FaceMenu, onAdd: () -> Unit, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val state = menu.state
    Dialog(onDismissRequest = onDismiss) {
        FeltPatch(
            felt = Felt.IVORY,
            shape = FeltShape(PANEL_CORNER),
            elevation = PANEL_ELEVATION,
            stitched = true,
            modifier = Modifier
                .widthIn(max = PANEL_MAX_WIDTH)
                .fillMaxWidth()
                .semantics { paneTitle = PEOPLE_LABEL }
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(PANEL_PADDING),
                verticalArrangement = Arrangement.spacedBy(PANEL_GAP)
            ) {
                if (state.people.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(PATCH_GAP),
                        verticalArrangement = Arrangement.spacedBy(PATCH_GAP)
                    ) {
                        state.people.forEach { person ->
                            NamePatch(person = person, menu = menu, enabled = !state.busy, onOpen = { onOpen(person.name) })
                        }
                    }
                }
                Text(text = PEOPLE_NOTE, style = RoomType.label, color = FeltInkMuted)
                FeltPillButton(label = ADD_PERSON_LABEL, onClick = onAdd, enabled = !state.busy, emphasized = true)
            }
        }
    }
}

/** One person: a stitched felt patch (a button) with their round picture and their name. */
@Composable
private fun NamePatch(person: HomePerson, menu: FaceMenu, enabled: Boolean, onOpen: () -> Unit) {
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(PATCH_HEIGHT / 2),
        elevation = PATCH_ELEVATION,
        stitched = true,
        onClick = onOpen,
        enabled = enabled,
        modifier = Modifier.heightIn(min = PATCH_HEIGHT)
    ) {
        Row(
            modifier = Modifier.heightIn(min = PATCH_HEIGHT).padding(start = PICTURE_INSET, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PatchPictureView(person, menu)
            Text(text = person.name, style = RoomType.menuSetting, color = FeltInk)
        }
    }
}

/** The patch's round picture ([patchPicture]), read off the main thread; decorative (the name says who). */
@Composable
private fun PatchPictureView(person: HomePerson, menu: FaceMenu) {
    Box(
        modifier = Modifier.size(PICTURE_SIZE).clip(CircleShape).background(AnohiniColors.PaperRaised),
        contentAlignment = Alignment.Center
    ) {
        when (val picture = patchPicture(person)) {
            is PatchPicture.Portrait -> FilledPicture(rememberImage(picture.image, PATCH_DECODE_PX, menu))
            PatchPicture.Crop -> FilledPicture(rememberFaceCrop(person, menu))
            is PatchPicture.Stored -> FilledPicture(rememberImage(picture.image, PATCH_DECODE_PX, menu))
            PatchPicture.Nothing -> Unit
        }
        if (person.drawing) GoldSpinner(PATCH_SPINNER)
    }
}
