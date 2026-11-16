package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors

/** Large enough to hit from arm's length, while the dots themselves stay small and quiet. */
private val MENU_TOUCH_TARGET = 64.dp
private val MENU_DOT_SIZE = 6.dp
private const val MENU_DOT_ALPHA = 0.55f
private const val MENU_BACKDROP_ALPHA = 0.35f

/**
 * Discreet three-dot menu for the person setting up the terminal.
 * [onCaptionNow] is non-null only in debug builds.
 */
@Composable
fun KioskMenuButton(
    onPairAnotherPhone: () -> Unit,
    onCaptionNow: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(MENU_TOUCH_TARGET)
                .clip(CircleShape)
                .background(AnohiniColors.PaperRaised.copy(alpha = MENU_BACKDROP_ALPHA))
                .clickable(onClickLabel = "Open menu", role = Role.Button) { expanded = true }
                .semantics { contentDescription = "Menu" },
            contentAlignment = Alignment.Center
        ) {
            MenuDots()
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            MenuItem("Pair another phone") {
                expanded = false
                onPairAnotherPhone()
            }
            onCaptionNow?.let { captionNow ->
                MenuItem("Caption now") {
                    expanded = false
                    captionNow()
                }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = AnohiniColors.DeepIndigo)
        },
        onClick = onClick
    )
}

@Composable
private fun MenuDots() {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .size(MENU_DOT_SIZE)
                    .clip(CircleShape)
                    .background(AnohiniColors.InkMuted.copy(alpha = MENU_DOT_ALPHA))
            )
        }
    }
}
