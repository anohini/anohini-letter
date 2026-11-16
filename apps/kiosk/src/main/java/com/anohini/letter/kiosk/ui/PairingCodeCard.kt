package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
 */
@Composable
fun PairingCodeCard(
    code: PairingCode,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null
) {
    LetterCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (onDone == null) "Pair a family phone" else "Pair another phone",
                style = MaterialTheme.typography.labelLarge,
                color = AnohiniColors.InkMuted
            )
            Text(
                text = code.displayText,
                style = MaterialTheme.typography.displayMedium,
                color = AnohiniColors.DeepIndigo
            )
            Text(
                text = "Enter this code in the Anohini Letter app. A new code appears every 10 minutes.",
                style = MaterialTheme.typography.bodyMedium,
                color = AnohiniColors.InkMuted
            )
            onDone?.let { done ->
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    TextButton(onClick = done) {
                        Text(text = "Done", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
