package com.anohini.letter.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.anohini.letter.designsystem.AnohiniColors

const val APP_TITLE = "Anohini Letter"

/** Ivory paper behind the system bars; content stays clear of bars, cutouts, and the keyboard. */
@Composable
fun PaperBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AnohiniColors.WarmIvory)
            .safeDrawingPadding(),
        content = content
    )
}

@Composable
fun AppTitle(modifier: Modifier = Modifier) {
    Text(
        text = APP_TITLE,
        style = MaterialTheme.typography.headlineLarge,
        color = AnohiniColors.DeepIndigo,
        modifier = modifier
    )
}
