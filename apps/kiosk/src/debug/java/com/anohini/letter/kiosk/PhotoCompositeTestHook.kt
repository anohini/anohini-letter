package com.anohini.letter.kiosk

import androidx.compose.runtime.Composable
import com.anohini.letter.kiosk.debug.PhotoCompositeTest

/** Debug builds: the menu's "Test photo composite" screen (the r16 clips exist only in debug). */
internal val photoCompositeTest: (@Composable (onDone: () -> Unit) -> Unit)? = { onDone -> PhotoCompositeTest(onDone) }
