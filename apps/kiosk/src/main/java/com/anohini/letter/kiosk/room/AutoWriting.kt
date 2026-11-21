package com.anohini.letter.kiosk.room

/**
 * Ano writes while the kiosk writes a note (pure; no Android). When captioning starts and
 * she is idle (target [AnoPose.IDLE]), she is asked to write a letter; when the note is
 * finished she is asked to finish: [AnoPose.LETTER_DONE] (she posts the letter into the
 * mailbox and returns to the desk) if the note was sent to the family, a plain return to
 * [AnoPose.IDLE] (she puts the pen down) otherwise.
 *
 * Only what this started is ended: a pose picked from the menu (including writing
 * itself) is never changed. [AnoDirector] handles clip boundaries and latest-request-wins.
 *
 * [active] is true while she writes because of a note.
 */
data class AutoWriting(val active: Boolean = false) {

    /** Captioning started; [state] is the director's. Returns the new state and a request, if any. */
    fun onCaptioningStarted(state: AnoState): Pair<AutoWriting, AnoPose?> =
        when {
            state.target == AnoPose.IDLE && !state.asksToWrite() -> AutoWriting(active = true) to AnoPose.WRITE_LETTER
            // Already writing (or about to, after the wall frame) because of an earlier note: keep going.
            active && state.asksToWrite() -> this to null
            else -> AutoWriting(active = false) to null
        }

    /**
     * The note is finished ([sent] to the family or not, or failed). Returns the new state
     * and a request, if any. Also when the writing has not started yet (deferred while
     * she carries the frame): the sending then follows the writing.
     */
    fun onNoteFinished(state: AnoState, sent: Boolean): Pair<AutoWriting, AnoPose?> {
        val request = if (active && state.asksToWrite()) {
            if (sent) AnoPose.LETTER_DONE else AnoPose.IDLE
        } else {
            null
        }
        return AutoWriting(active = false) to request
    }

    private fun AnoState.asksToWrite(): Boolean = target == AnoPose.WRITE_LETTER || AnoPose.WRITE_LETTER in deferred
}
