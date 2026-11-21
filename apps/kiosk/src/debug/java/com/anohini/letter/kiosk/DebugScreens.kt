package com.anohini.letter.kiosk

import com.anohini.letter.kiosk.debug.PhotoCompositeTest
import com.anohini.letter.kiosk.debug.WallFrameTest
import com.anohini.letter.kiosk.ui.DebugScreen

/** Debug builds: the menu's full-screen tests (they use debug-only material and a drawn placeholder picture). */
internal val debugScreens: List<DebugScreen> = listOf(
    DebugScreen("Test photo composite") { onDone -> PhotoCompositeTest(onDone) },
    DebugScreen("Test wall frame") { onDone -> WallFrameTest(onDone) }
)
