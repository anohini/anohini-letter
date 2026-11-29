package com.anohini.letter.family.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.AnohiniSymbol
import com.anohini.letter.family.household.PAIRING_CODE_LENGTH
import com.anohini.letter.family.household.PAIRING_PROMPT
import com.anohini.letter.family.household.QUICK_HOME_NAMES
import com.anohini.letter.family.household.WHO_LIVES_THERE_LABEL
import com.anohini.letter.family.household.pairButtonLabel
import com.anohini.letter.family.session.PAIRING_PHONE_PLACEHOLDER
import com.anohini.letter.family.session.PairingForm
import com.anohini.letter.family.session.pairingPhoneLabel

const val PAIRING_CODE_LABEL = "Code on the home screen"
const val PAIRING_WORKING_LABEL = "Pairing..."
const val CLOSE_LABEL = "Close"

/** What the pairing screen can ask for. */
class PairingCallbacks(
    val onCodeChanged: (String) -> Unit,
    val onLabelChanged: (String) -> Unit,
    val onPhoneChanged: (String) -> Unit,
    val onPair: () -> Unit,
    val onCancel: () -> Unit
)

/**
 * Pairing a home (the first run, or "+" on Home), on the felt: the Anohini symbol, "Type the
 * code from the home screen.", six Deep Indigo code boxes, "Who lives there?" with the quick
 * names (Mom, Dad, Grandma, Grandpa), the home's phone number for "Call" (optional, kept on
 * this phone only), and the gold "Pair with Mom's home". Adding a further home shows a cross
 * to go back ([canCancel]). Next comes the character screen. iOS: `PairingScreen.swift`.
 */
@Composable
fun PairingScreen(form: PairingForm, canCancel: Boolean, callbacks: PairingCallbacks) {
    if (canCancel) BackHandler(onBack = callbacks.onCancel)
    val codeFocus = remember { FocusRequester() }
    // The code first; a code already there (the demo) leaves the screen in view.
    LaunchedEffect(Unit) { if (form.codeInput.isEmpty()) runCatching { codeFocus.requestFocus() } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .feltFill(FamilyFelt.IVORY)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            if (canCancel) {
                PlainIconButton(Icons.Outlined.Close, CLOSE_LABEL, callbacks.onCancel, Modifier.padding(start = 0.dp), color = Palette.inkMuted, enabled = !form.isWorking)
            }
            Box(Modifier.fillMaxWidth().padding(top = if (canCancel) 0.dp else 26.dp), contentAlignment = Alignment.Center) {
                AnohiniSymbol(width = 81.dp, modifier = Modifier.semantics { contentDescription = "Anohini" })
            }
            Text(PAIRING_PROMPT, style = FeltType.prompt, color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            CodeBoxes(form.codeInput, callbacks.onCodeChanged, codeFocus, enabled = !form.isWorking)
            NameField(form, callbacks.onLabelChanged)
            PhoneField(
                label = pairingPhoneLabel(form.labelInput),
                number = form.phoneInput,
                onNumberChange = callbacks.onPhoneChanged,
                placeholder = PAIRING_PHONE_PLACEHOLDER,
                enabled = !form.isWorking
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            form.message?.let { Text(it, style = FeltType.quiet, color = Palette.ink, textAlign = TextAlign.Center) }
            GoldButton(
                label = if (form.isWorking) PAIRING_WORKING_LABEL else pairButtonLabel(form.labelInput),
                onClick = callbacks.onPair,
                busy = form.isWorking,
                enabled = form.canSubmit
            )
        }
    }
}

/**
 * The six digits in Deep Indigo felt boxes stitched in gold, over one number field (the
 * keyboard types into it). TalkBack hears the field, not the boxes.
 */
@Composable
private fun CodeBoxes(code: String, onCodeChanged: (String) -> Unit, focus: FocusRequester, enabled: Boolean) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = code,
        onValueChange = onCodeChanged,
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(AnohiniColors.WarmIvory.copy(alpha = 0f)),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = PAIRING_CODE_LABEL },
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.alpha(0f).size(1.dp)) { inner() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(PAIRING_CODE_LENGTH) { index ->
                        val active = focused && index == minOf(code.length, PAIRING_CODE_LENGTH - 1)
                        val stitch = Stitch(AnohiniColors.WarmGold.copy(alpha = if (active) 1f else 0.8f), if (active) 2.dp else 1.5.dp, 3.5.dp)
                        Box(
                            modifier = Modifier.size(width = 44.dp, height = 56.dp).felted(FamilyFelt.INDIGO, 10.dp, stitch, Shade.PATCH),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(code.getOrNull(index)?.toString().orEmpty(), style = FeltType.code, color = Palette.warmIvory)
                        }
                    }
                }
            }
        }
    )
}

/** "Who lives there?", the name on paper, and the quick names under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameField(form: PairingForm, onLabelChanged: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(WHO_LIVES_THERE_LABEL, style = FeltType.fieldLabel, color = Palette.ink)
        PaperTextField(
            value = form.labelInput,
            onValueChange = onLabelChanged,
            label = WHO_LIVES_THERE_LABEL,
            style = FeltType.nameField,
            radius = 14.dp,
            enabled = !form.isWorking,
            keyboardOptions = nameKeyboard(ImeAction.Next),
            keyboardActions = KeyboardActions.Default
        )
        FlowRow(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_HOME_NAMES.forEach { name ->
                Text(
                    text = name,
                    style = FeltType.smallButton,
                    color = Palette.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Palette.paperRaised.copy(alpha = 0.7f))
                        .dashedEdge(Palette.deepIndigo.copy(alpha = 0.3f), 100.dp, inset = 3.25.dp)
                        .pressable(enabled = !form.isWorking) { onLabelChanged(name) }
                        .semantics { selected = form.labelInput == name }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}
