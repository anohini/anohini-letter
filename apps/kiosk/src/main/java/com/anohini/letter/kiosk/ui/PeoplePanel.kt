package com.anohini.letter.kiosk.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import com.anohini.letter.kiosk.faces.RegisteredPerson

// The same felt card as the face dialogs (the shared felt dialog's sizes).
private val PANEL_CORNER = 24.dp
private val PANEL_ELEVATION = 12.dp
private val PANEL_MAX_WIDTH = 480.dp
private val PANEL_PADDING = 24.dp
private val PANEL_GAP = 16.dp

private val PATCH_HEIGHT = 64.dp
private val PATCH_ELEVATION = 2.dp
private val PATCH_GAP = 8.dp

/** Inside the patch's stitch (6 dp in from its edge). */
private val FACE_INSET = 10.dp
private val FACE_SIZE = PATCH_HEIGHT - FACE_INSET * 2
private val REMOVE_TARGET = 48.dp
private val REMOVE_MARK = 14.dp
private val REMOVE_STROKE = 2.5.dp
private const val DISABLED_ALPHA = 0.5f

/**
 * Menu "People": a felt card with few words and no heading. The registered people as
 * felt name patches (each with the small face crop kept on this terminal, shown only
 * here, and a remove "x" that asks first, [onRemove]); the one line [PEOPLE_NOTE] under
 * them; and the "Add a person" pill ([onAdd]). With nobody registered, just the line and
 * the pill. Tapping outside or Back calls [onDismiss].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeoplePanel(menu: FaceMenu, onAdd: () -> Unit, onRemove: (String) -> Unit, onDismiss: () -> Unit) {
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
                if (!state.people.isEmpty) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(PATCH_GAP),
                        verticalArrangement = Arrangement.spacedBy(PATCH_GAP)
                    ) {
                        state.people.people.forEach { person ->
                            NamePatch(person = person, loadFace = menu.loadFace, enabled = !state.busy, onRemove = { onRemove(person.name) })
                        }
                    }
                }
                Text(text = PEOPLE_NOTE, style = RoomType.label, color = FeltInkMuted)
                FeltPillButton(
                    label = ADD_PERSON_LABEL,
                    onClick = onAdd,
                    enabled = !state.busy,
                    emphasized = true,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

/** One person: a stitched felt patch with their face crop, their name and the remove mark. */
@Composable
private fun NamePatch(person: RegisteredPerson, loadFace: suspend (RegisteredPerson) -> Bitmap?, enabled: Boolean, onRemove: () -> Unit) {
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(PATCH_HEIGHT / 2),
        elevation = PATCH_ELEVATION,
        stitched = true,
        modifier = Modifier.heightIn(min = PATCH_HEIGHT)
    ) {
        Row(
            modifier = Modifier.heightIn(min = PATCH_HEIGHT).padding(start = FACE_INSET, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FaceCrop(person, loadFace)
            // Weighted, so a long name wraps instead of pushing the remove mark out.
            Text(text = person.name, style = RoomType.menuSetting, color = FeltInk, modifier = Modifier.weight(1f, fill = false))
            RemoveMark(description = forgetQuestion(person.name), enabled = enabled, onClick = onRemove)
        }
    }
}

/**
 * The face crop, read and decoded off the main thread; a new face (a new key) reloads it.
 * Decorative for TalkBack: the name beside it says who it is.
 */
@Composable
private fun FaceCrop(person: RegisteredPerson, loadFace: suspend (RegisteredPerson) -> Bitmap?) {
    val image by produceState<ImageBitmap?>(initialValue = null, person) {
        value = loadFace(person)?.asImageBitmap()
    }
    Box(modifier = Modifier.size(FACE_SIZE).clip(CircleShape).background(AnohiniColors.SoftSilver)) {
        image?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

/** A small cross-stitched "x" in a 48 dp touch target. */
@Composable
private fun RemoveMark(description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(REMOVE_TARGET)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClickLabel = description, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(REMOVE_MARK)) {
            val stroke = REMOVE_STROKE.toPx()
            drawLine(FeltInk, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
            drawLine(FeltInk, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
        }
    }
}
