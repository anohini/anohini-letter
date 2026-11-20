package com.anohini.letter.kiosk

import androidx.compose.runtime.Composable

/** Release builds: no photo composite test (its clips and quads are debug-only material). */
internal val photoCompositeTest: (@Composable (onDone: () -> Unit) -> Unit)? = null
