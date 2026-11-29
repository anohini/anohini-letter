package com.anohini.letter.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.homeSettingsLabel
import com.anohini.letter.family.household.phoneFieldLabel
import com.anohini.letter.family.household.possessive
import com.anohini.letter.family.pictures.CHARACTER_ROW_TITLE
import com.anohini.letter.family.pictures.CharacterImage
import com.anohini.letter.family.pictures.NO_CHARACTER_ROW_TITLE
import com.anohini.letter.family.pictures.characterRowNote
import kotlinx.coroutines.delay

const val REMOVE_HOME_LABEL = "Remove this home from this phone"
const val RENAME_LABEL = "Rename"

/** What a home's settings can ask for. */
class SettingsCallbacks(
    val onDismiss: () -> Unit,
    val onRename: (String) -> Unit,
    val onRemove: () -> Unit,
    val onPhoneChanged: (String) -> Unit,
    /** The character row; null when the app offers no pictures. */
    val onOpenCharacter: (() -> Unit)?
)

/** Which dialog is open over a home's settings. */
private enum class HomeDialog { RENAME, REMOVE }

/**
 * A home's settings (from "..." on its detail, or "Call" without a number), a felt sheet with
 * few words: the name patch and Rename; the picture character (its row opens the character
 * screen); "Mom's number for Call", kept on this phone only; and "Remove this home from this
 * phone" (asks first). iOS: `HomeSettingsSheet.swift`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeSettingsSheet(home: Home, phone: String, character: CharacterImage?, focusPhone: Boolean, callbacks: SettingsCallbacks) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dialog by rememberSaveable { mutableStateOf<HomeDialog?>(null) }
    val phoneFocus = remember { FocusRequester() }
    LaunchedEffect(focusPhone) {
        if (!focusPhone) return@LaunchedEffect
        // After the sheet has risen, so the keyboard comes up with it.
        delay(450)
        runCatching { phoneFocus.requestFocus() }
    }
    ModalBottomSheet(
        onDismissRequest = callbacks.onDismiss,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Palette.warmIvory,
        // The felt reaches the sheet's edges: its own handle, and the bar's inset inside the felt.
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .feltFill(FamilyFelt.IVORY)
                .navigationBarsPadding()
                .semantics { contentDescription = homeSettingsLabel(home.label) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.72f)
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally), color = Palette.inkMuted.copy(alpha = 0.5f))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    NamePatch(home.label, Modifier.asHeading(), size = NamePatchSize.SHEET)
                    Box(
                        modifier = Modifier
                            .size(TOUCH_SIZE)
                            .clip(CircleShape)
                            .background(Palette.paperRaised.copy(alpha = 0.7f))
                            .pressable { dialog = HomeDialog.RENAME }
                            .semantics { contentDescription = "$RENAME_LABEL ${home.label}" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(20.dp))
                    }
                }
                callbacks.onOpenCharacter?.let { CharacterRow(home, character, it) }
                PhoneField(phoneFieldLabel(home.label), phone, callbacks.onPhoneChanged, focusRequester = phoneFocus)
                Spacer(Modifier.weight(1f))
                Text(
                    text = REMOVE_HOME_LABEL,
                    style = FeltType.smallButton,
                    color = Palette.notice,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = TOUCH_SIZE)
                        .pressable { dialog = HomeDialog.REMOVE }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }
    }
    when (dialog) {
        HomeDialog.RENAME -> RenameHomeDialog(home, onSave = { dialog = null; callbacks.onRename(it) }, onDismiss = { dialog = null })
        HomeDialog.REMOVE -> RemoveHomeDialog(home, onRemove = { dialog = null; callbacks.onRemove() }, onDismiss = { dialog = null })
        null -> Unit
    }
}

/** The picture character in a Deep Indigo felt ring: whether she is in Ano's pictures, and "Change" (or "Add") to the character screen. */
@Composable
private fun CharacterRow(home: Home, character: CharacterImage?, onOpen: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.felted(FamilyFelt.INDIGO, 30.dp, shade = Shade.PATCH).padding(4.dp).clearAndSetSemantics { }) {
            if (character != null) {
                CharacterAvatar(character.jpeg, 52.dp)
            } else {
                Box(Modifier.size(52.dp).clip(CircleShape).background(Palette.paperRaised), contentAlignment = Alignment.Center) {
                    Text(home.label.take(1), style = FeltType.nameSheet, color = Palette.ink)
                }
            }
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (character == null) NO_CHARACTER_ROW_TITLE else CHARACTER_ROW_TITLE, style = FeltType.fieldLabel, color = Palette.ink)
            Text(characterRowNote(home.label), style = FeltType.quiet, color = Palette.inkQuiet)
        }
        val spoken = if (character == null) "Add ${home.label} to Ano's pictures" else "Change ${possessive(home.label)} picture character"
        Text(
            text = if (character == null) "Add" else "Change",
            style = FeltType.smallButton.copy(textDecoration = TextDecoration.Underline),
            color = Palette.ink,
            modifier = Modifier
                .defaultMinSize(minHeight = TOUCH_SIZE)
                .pressable(onClick = onOpen)
                .clearAndSetSemantics { contentDescription = spoken }
                .padding(horizontal = 6.dp, vertical = 14.dp)
        )
    }
}
