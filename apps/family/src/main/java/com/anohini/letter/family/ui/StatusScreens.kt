package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors

@Composable
fun StartingScreen() {
    PaperBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppTitle()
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
                color = AnohiniColors.DeepIndigo,
                textAlign = TextAlign.Center
            )
            Button(onClick = onRetry) { Text("Try again") }
        }
    }
}
