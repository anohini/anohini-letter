package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.frame.mayStartFramePlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Ano posts the daily letter (docs/ano-behavior.md, "Daily letter sent (morning)"): once the
 * letter has gone out to the family ([letterSent]), she plays the posting motion
 * ([AnoPose.LETTER_DONE]: she takes the pen, then posts the letter into the mailbox and is
 * back at her desk) at the first moment [allowed] lets her ([mayPostDailyLetter] with the
 * current night, writing and morning state): after the morning's walk-in and stretch, resting
 * at the desk with nothing else going on. The posting counts as a letter in the mailbox like
 * any other, so Nihi comes for it 5 to 10 minutes later
 * ([com.anohini.letter.kiosk.room.nihi.NihiVisitRunner] counts every posting).
 *
 * Letters sent before she could post them make one posting. [waiting] is true from a send
 * until she is asked to post. Main thread (the director is not thread-safe).
 */
class DailyLetterPost(
    private val director: AnoDirector,
    private val allowed: (AnoState) -> Boolean
) {
    private val _waiting = MutableStateFlow(false)

    /** True while a sent letter waits for her to post it. */
    val waiting: StateFlow<Boolean> = _waiting.asStateFlow()

    /** The daily letter has gone out to the family: she posts it at the next free moment. */
    fun letterSent() {
        _waiting.value = true
    }

    /** Runs until cancelled. */
    suspend fun run() {
        while (true) {
            _waiting.first { it }
            director.state.first { allowed(it) }
            // Nothing suspends from this check to the request: Nihi and the wall frame may be
            // waiting for the same free moment, and whoever asks first gets it.
            if (_waiting.value && allowed(director.state.value)) {
                _waiting.value = false
                director.request(AnoPose.LETTER_DONE)
            }
        }
    }
}

/**
 * The daily letter's posting starts only when Nihi's visit could ([mayStartFramePlan] and no
 * request waiting, [AnoState.deferred]: by day, resting at her desk with nothing else asked
 * for, no plan, no note being [writing]) and no night or morning sequence is under way
 * ([inRoomSequence], [RoomNight.inSequence]: the morning's walk-in and stretch come first).
 */
fun mayPostDailyLetter(state: AnoState, night: Boolean, writing: Boolean, inRoomSequence: Boolean): Boolean =
    !inRoomSequence && mayStartFramePlan(state, night, writing) && state.deferred.isEmpty()
