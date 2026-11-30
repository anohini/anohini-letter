package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.WHO_LIVES_THERE_LABEL
import com.anohini.letter.family.household.homeLabelInput

const val REMOVE_LABEL = "Remove"
const val KEEP_LABEL = "Keep"
const val SAVE_LABEL = "Save"
const val CANCEL_LABEL = "Cancel"

/** "Rename": the home's name on this phone, in a felt dialog. iOS: `HomeDialogs.swift`. */
@Composable
fun RenameHomeDialog(home: Home, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable(home.householdId) { mutableStateOf(home.label) }
    FamilyDialog(
        title = "Rename this home?",
        actions = listOf(FeltDialogAction(CANCEL_LABEL, onDismiss), FeltDialogAction(SAVE_LABEL, { onSave(text) }, main = true)),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(WHO_LIVES_THERE_LABEL, style = FeltType.label, color = Palette.inkQuiet)
            PaperTextField(
                value = text,
                onValueChange = { text = homeLabelInput(it) },
                label = WHO_LIVES_THERE_LABEL,
                style = FeltType.nameField,
                keyboardOptions = nameKeyboard(),
                keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                modifier = Modifier
            )
        }
    }
}

/** "Remove": the phone forgets the home after asking (pairing again needs a new code). */
@Composable
fun RemoveHomeDialog(home: Home, onRemove: () -> Unit, onDismiss: () -> Unit) {
    FamilyDialog(
        title = "Remove ${home.label}?",
        actions = listOf(FeltDialogAction(KEEP_LABEL, onDismiss), FeltDialogAction(REMOVE_LABEL, onRemove, main = true)),
        onDismiss = onDismiss
    ) {
        DialogBody("This phone will forget this home. To see it again, pair with a new code.")
    }
}
