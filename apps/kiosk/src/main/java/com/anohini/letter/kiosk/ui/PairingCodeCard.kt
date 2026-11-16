package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.kiosk.household.PairingCode

/** Calm, readable pairing prompt shown until a family phone has joined. */
@Composable
fun PairingCodeCard(code: PairingCode, modifier: Modifier = Modifier) {
    LetterCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Pair a family phone",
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
        }
    }
}
