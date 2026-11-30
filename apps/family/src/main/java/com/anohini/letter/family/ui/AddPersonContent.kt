package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.people.AddPersonForm
import com.anohini.letter.family.people.CHOOSE_FACE_PHOTO_LABEL
import com.anohini.letter.family.people.FACE_PREVIEW_LABEL
import com.anohini.letter.family.people.MAX_FACE_EDGE_PX
import com.anohini.letter.family.people.PERSON_NAME_LABEL
import com.anohini.letter.family.people.PREPARING_FACE_LABEL
import com.anohini.letter.family.people.Person
import com.anohini.letter.family.people.TAKE_PHOTO_LABEL
import com.anohini.letter.family.people.addPersonConsentText
import com.anohini.letter.family.people.addPersonTitle
import com.anohini.letter.family.people.canSend
import com.anohini.letter.family.people.nameMessage

/** What Add a person can ask for. */
class AddPersonCallbacks(
    val onNameChanged: (String) -> Unit,
    val onPhotoPicked: (String) -> Unit,
    val onNoCamera: () -> Unit,
    val onSend: () -> Unit
)

/**
 * Add a person to a home (board F1), in the people sheet: the name, the photo taken or
 * chosen (in a gold-stitched frame), "Take a photo" and "Choose a photo", the small consent
 * line, and the gold "Send and draw <Name>" at the bottom right, on with a name and a photo.
 * The camera's shot is deleted once it is read. iOS: `AddPersonView.swift`.
 */
@Composable
fun ColumnScope.AddPersonContent(home: Home, form: AddPersonForm, people: List<Person>, callbacks: AddPersonCallbacks) {
    val photos = rememberFacePhotoActions(onPicked = callbacks.onPhotoPicked, onNoCamera = callbacks.onNoCamera)
    val focus = LocalFocusManager.current
    // The camera's file is read once the photo is ready (or could not be): then it goes.
    LaunchedEffect(form.isPreparing) { if (!form.isPreparing) photos.discardShot() }
    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(addPersonTitle(home.label), style = FeltType.sheetTitle, color = Palette.ink, modifier = Modifier.asHeading())
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(PERSON_NAME_LABEL, style = FeltType.fieldLabel, color = Palette.ink)
            PaperTextField(
                value = form.nameInput,
                onValueChange = callbacks.onNameChanged,
                label = PERSON_NAME_LABEL,
                style = FeltType.nameField,
                enabled = !form.isSending,
                keyboardOptions = nameKeyboard(),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() })
            )
            form.nameMessage(people, home.label)?.let { Text(it, style = FeltType.quiet, color = Palette.ink) }
        }
        FacePreview(form, Modifier.align(Alignment.CenterHorizontally))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaperPill(TAKE_PHOTO_LABEL, onClick = photos.take, enabled = !form.isSending, modifier = Modifier.weight(1f))
            PaperPill(CHOOSE_FACE_PHOTO_LABEL, onClick = photos.choose, enabled = !form.isSending, modifier = Modifier.weight(1f))
        }
        Text(addPersonConsentText(home.label), style = FeltType.note, color = Palette.inkQuiet)
        form.message?.let { Text(it, style = FeltType.quiet, color = Palette.ink) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        GoldPill(form.sendLabel, onClick = callbacks.onSend, enabled = form.canSend(people), busy = form.isSending)
    }
}

/** The photo taken or chosen, cropped into a 220 x 260 gold-stitched frame; empty paper before; a spinner while it is read. */
@Composable
private fun FacePreview(form: AddPersonForm, modifier: Modifier = Modifier) {
    val face = form.face
    val label = when {
        form.isPreparing -> PREPARING_FACE_LABEL
        face != null -> FACE_PREVIEW_LABEL
        else -> null
    }
    GoldStitchedTile(
        modifier = modifier
            .size(width = 220.dp, height = 260.dp)
            .clearAndSetSemantics { label?.let { contentDescription = it } },
        radius = 18.dp
    ) {
        when {
            form.isPreparing -> CircularProgressIndicator(color = Palette.warmGold, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            face != null -> CroppedJpeg("add-face-${form.pick}", face.jpeg, MAX_FACE_EDGE_PX / 2)
            else -> LineIconView(LineIcon.PHOTO, Palette.warmGold, 40.dp)
        }
    }
}
