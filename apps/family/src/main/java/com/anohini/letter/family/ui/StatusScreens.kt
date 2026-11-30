package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.AnohiniLetterLogo
import com.anohini.letter.designsystem.logoClearSpace

private val STARTING_LOGO_WIDTH = 160.dp

@Composable
fun StartingScreen() {
    PaperBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The start screen carries the Anohini Letter logo with Ano, like the cover of a box.
            AnohiniLetterLogo(
                width = STARTING_LOGO_WIDTH,
                modifier = Modifier.padding(bottom = logoClearSpace(STARTING_LOGO_WIDTH))
            )
            CircularProgressIndicator(color = AnohiniColors.WarmGold)
        }
    }
}

@Composable
fun StartupFailedScreen(message: String, onRetry: () -> Unit) {
    PaperBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppTitle()
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = LetterInk,
                textAlign = TextAlign.Center
            )
            LetterPillButton(label = "Try again", onClick = onRetry, emphasized = true)
        }
    }
}
