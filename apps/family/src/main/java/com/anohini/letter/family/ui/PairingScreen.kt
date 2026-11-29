package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniStackedLogo
import com.anohini.letter.designsystem.logoClearSpace
import com.anohini.letter.family.FamilyUiState

/** The field says where the code is; no separate instruction. */
const val PAIRING_CODE_LABEL = "Code on the home terminal"
const val PAIRING_PRIVACY_TEXT = "Words only, never camera images."

/** Joining a home: the logo, the code field and "Pair" on felt, and one line on what is shared. */
@Composable
fun PairingScreen(
    state: FamilyUiState.Pairing,
    onCodeChanged: (String) -> Unit,
    onPair: () -> Unit
) {
    PaperBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            WelcomeLogo()
            // The same stitched felt as the pairing card on the home terminal.
            LetterFeltCard {
                PairingForm(state = state, onCodeChanged = onCodeChanged, onPair = onPair)
            }
            QuietText(PAIRING_PRIVACY_TEXT, modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally))
        }
    }
}

/**
 * The stacked logo (symbol above the wordmark) on the first screen a new user sees,
 * centered with the guideline clear space and more room below.
 */
@Composable
private fun WelcomeLogo() {
    AnohiniStackedLogo(
        width = WELCOME_LOGO_WIDTH,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = logoClearSpace(WELCOME_LOGO_WIDTH) * 2, bottom = logoClearSpace(WELCOME_LOGO_WIDTH))
            .wrapContentWidth(Alignment.CenterHorizontally)
    )
}

@Composable
private fun PairingForm(
    state: FamilyUiState.Pairing,
    onCodeChanged: (String) -> Unit,
    onPair: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LetterTextField(
            value = state.codeInput,
            onValueChange = onCodeChanged,
            label = PAIRING_CODE_LABEL,
            enabled = !state.isWorking,
            textStyle = MaterialTheme.typography.headlineMedium,
            visualTransformation = GroupedCodeTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (state.canSubmit) onPair() })
        )
        state.message?.let { message ->
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = LetterInk)
        }
        LetterPillButton(
            label = if (state.isWorking) "Pairing..." else "Pair",
            onClick = onPair,
            enabled = state.canSubmit,
            emphasized = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private const val CODE_GROUP = 3

/** Comfortably above the guideline minimum (112 dp) on a phone held in the hand. */
private val WELCOME_LOGO_WIDTH = 160.dp

/** Shows "123456" as "123 456", the way the home terminal displays it. */
private object GroupedCodeTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.length <= CODE_GROUP) return TransformedText(text, OffsetMapping.Identity)
        val grouped = raw.take(CODE_GROUP) + " " + raw.drop(CODE_GROUP)
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                if (offset > CODE_GROUP) offset + 1 else offset

            override fun transformedToOriginal(offset: Int): Int =
                if (offset > CODE_GROUP) offset - 1 else offset
        }
        return TransformedText(AnnotatedString(grouped), mapping)
    }
}
