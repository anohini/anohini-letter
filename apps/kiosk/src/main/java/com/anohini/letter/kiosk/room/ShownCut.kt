package com.anohini.letter.kiosk.room

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which of the director's cuts ([AnoState.cutId]) the room's video shows. The playlist
 * reports a cut once the player has drawn its first frame ([AnoPlaylist]), a moment after
 * the director made it (the player seeks and decodes first). [RoomNight] waits for it, so
 * the theme, and the wall above the video with it, change on the same frame as the picture.
 * Owned by the view model, so it outlives the room's players. Main thread.
 */
class ShownCut {
    private val _id = MutableStateFlow(0)
    val id: StateFlow<Int> = _id.asStateFlow()

    /** The player has drawn the first frame of the director's cut [cutId]. */
    fun shown(cutId: Int) {
        _id.value = cutId
    }
}
