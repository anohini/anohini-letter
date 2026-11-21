package com.anohini.letter.kiosk.ui

import androidx.compose.runtime.Composable

/** A full-screen debug test opened from the menu (debug builds only); [content] calls onDone to close. */
class DebugScreen(val label: String, val content: @Composable (onDone: () -> Unit) -> Unit)
