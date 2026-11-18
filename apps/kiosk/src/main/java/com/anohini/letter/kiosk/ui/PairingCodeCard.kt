package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.kiosk.household.PairingCode

/**
 * Calm, readable pairing prompt: shown until a family phone has joined, or on request
 * ("Pair another phone"), in which case [onDone] closes it.
 *
 * Sits on its own full-width row under the clock on the portrait kiosk. Compact: the
 * Done button shares the code's row (always visible), and the hint wraps below. If
 * the space above the caption is too short, the card scrolls instead of cutting text off.
 */
@Composable
fun PairingCodeCard(
    code: PairingCode,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null
) {
    LetterCard(modifier = modifier) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (onDone == null) "Pair a family phone" else "Pair another phone",
                style = MaterialTheme.typography.labelLarge,
                color = AnohiniColors.InkMuted
            )
            CodeRow(code = code, onDone = onDone)
            Text(
                text = "Enter this code in the Anohini Letter app. It changes every 10 minutes.",
                style = MaterialTheme.typography.labelLarge,
                color = AnohiniColors.InkMuted
            )
        }
    }
}

@Composable
private fun CodeRow(code: PairingCode, onDone: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = code.displayText,
            style = MaterialTheme.typography.headlineLarge,
            color = AnohiniColors.DeepIndigo
        )
        onDone?.let { done ->
            TextButton(onClick = done) {
                Text(text = "Done", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
