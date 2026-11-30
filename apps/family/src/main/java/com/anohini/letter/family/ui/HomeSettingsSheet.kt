package com.anohini.letter.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.homeSettingsLabel
import com.anohini.letter.family.household.phoneFieldLabel
import com.anohini.letter.family.people.PeopleUiState
import com.anohini.letter.family.people.cards
import kotlinx.coroutines.delay

const val REMOVE_HOME_LABEL = "Remove this home from this phone"
const val RENAME_LABEL = "Rename"

/** What a home's settings can ask for. */
class SettingsCallbacks(
    val onDismiss: () -> Unit,
    val onRename: (String) -> Unit,
    val onRemove: () -> Unit,
    val onPhoneChanged: (String) -> Unit,
    /** The People section; null when the app offers no pictures. */
    val people: PeopleCallbacks?
)

/** Which dialog is open over a home's settings. */
private enum class HomeDialog { RENAME, REMOVE }

/**
 * A home's settings (from "..." on its detail, or "Call" without a number), a felt sheet with
 * few words (board 5): the name patch and Rename; "People at Mom's home" (each person opens
 * their card; "Add a person"); "Mom's number for Call", kept on this phone only; and "Remove
 * this home from this phone" (asks first). [uid] is this phone's ("Added by you").
 * iOS: `HomeSettingsSheet.swift`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeSettingsSheet(home: Home, phone: String, people: PeopleUiState, uid: String?, focusPhone: Boolean, callbacks: SettingsCallbacks) {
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
                    .fillMaxHeight(0.86f)
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally), color = Palette.inkMuted.copy(alpha = 0.5f))
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    NameRow(home) { dialog = HomeDialog.RENAME }
                    callbacks.people?.let { PeopleSection(home, people.cards(uid), people.isFull, it) }
                    PhoneField(phoneFieldLabel(home.label), phone, callbacks.onPhoneChanged, focusRequester = phoneFocus)
                }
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

/** The home's name patch and the round Rename button beside it. */
@Composable
private fun NameRow(home: Home, onRename: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        NamePatch(home.label, Modifier.asHeading(), size = NamePatchSize.SHEET)
        Box(
            modifier = Modifier
                .size(TOUCH_SIZE)
                .clip(CircleShape)
                .background(Palette.paperRaised.copy(alpha = 0.7f))
                .pressable(onClick = onRename)
                .semantics { contentDescription = "$RENAME_LABEL ${home.label}" },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Edit, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(20.dp))
        }
    }
}
