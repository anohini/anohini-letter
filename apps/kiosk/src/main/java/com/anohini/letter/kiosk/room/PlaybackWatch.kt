package com.anohini.letter.kiosk.room

/** How long the room's player may stand still while it should move before it counts as stuck. */
const val PLAYBACK_STALL_MILLIS = 5_000L

/** How often the room looks at its player while the activity is started. */
const val PLAYBACK_CHECK_MILLIS = 1_000L

/** Where the player is: the item in its playlist, that clip, and the position in it. */
data class PlaybackPlace(val itemIndex: Int, val mediaId: String?, val positionMs: Long)

/**
 * One look at the room's player: whether it should move now (the activity is started and a
 * clip plays, not a rest), whether it has failed (idle after an error), and where it is.
 */
data class PlaybackLook(val shouldMove: Boolean, val failed: Boolean, val place: PlaybackPlace)

/**
 * Notices a stuck room player: one that should move, or has failed, and has not left its
 * place for [stallMillis]. A rest or a stopped activity is never stuck, and the wait starts
 * over after one. Clips are 5 or 10 s of continuous motion, and the player needs well under
 * a second to start one, so a player standing still that long mid-clip is not coming back.
 * Immutable: [next] is the watch after one more look.
 */
data class PlaybackWatch(
    val stallMillis: Long = PLAYBACK_STALL_MILLIS,
    val stuck: Boolean = false,
    private val place: PlaybackPlace? = null,
    private val stillSinceMillis: Long = 0L
) {
    fun next(look: PlaybackLook, nowMillis: Long): PlaybackWatch = when {
        !look.shouldMove && !look.failed -> PlaybackWatch(stallMillis)
        look.place != place -> PlaybackWatch(stallMillis, place = look.place, stillSinceMillis = nowMillis)
        else -> copy(stuck = nowMillis - stillSinceMillis >= stallMillis)
    }
}
