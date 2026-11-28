package com.anohini.letter.kiosk.room

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope

/**
 * The cut shown by a room video that draws each of [director]'s cuts at once (its first
 * frame on screen with no delay), for tests about the order of things, not about that wait.
 */
fun TestScope.everyCutShown(director: AnoDirector): StateFlow<Int> {
    val shown = ShownCut()
    backgroundScope.launch { director.state.collect { shown.shown(it.cutId) } }
    return shown.id
}
