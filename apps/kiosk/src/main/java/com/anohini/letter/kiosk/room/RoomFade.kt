package com.anohini.letter.kiosk.room

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The room fades to dark over this long (and back), so a cut is never seen. */
const val ROOM_FADE_MILLIS = 500L

/** Dark this long after the cut, so the player shows the new clip's first frame before the fade back. */
const val ROOM_FADE_SETTLE_MILLIS = 300L

/**
 * A fade through dark over Ano's room. [dark] is what the room should fade to; the UI
 * animates towards it over [ROOM_FADE_MILLIS].
 */
class RoomFade {
    private val _dark = MutableStateFlow(false)
    val dark: StateFlow<Boolean> = _dark.asStateFlow()

    /** Fades to dark, runs [whileDark], and fades back (also when cancelled). */
    suspend fun through(whileDark: () -> Unit) {
        try {
            _dark.value = true
            delay(ROOM_FADE_MILLIS)
            whileDark()
            delay(ROOM_FADE_SETTLE_MILLIS)
        } finally {
            _dark.value = false
        }
    }
}
