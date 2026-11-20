package com.anohini.letter.kiosk.room

/**
 * Ano writes while the kiosk writes a note (pure; no Android). When captioning starts and
 * she is idle (target [AnoPose.IDLE]), she is asked to write a letter; when the note is
 * finished she is asked to finish: [AnoPose.LETTER_DONE] (then idle, by itself) if the
 * note was sent to the family, a plain return to [AnoPose.IDLE] otherwise.
 *
 * Only what this started is ended: a pose picked from the menu (including writing
 * itself) is never changed. [AnoDirector] handles clip boundaries and latest-request-wins.
 *
 * [active] is true while she writes because of a note.
 */
data class AutoWriting(val active: Boolean = false) {

    /** Captioning started; [target] is the director's current target. Returns the new state and a request, if any. */
    fun onCaptioningStarted(target: AnoPose): Pair<AutoWriting, AnoPose?> =
        when {
            target == AnoPose.IDLE -> AutoWriting(active = true) to AnoPose.WRITE_LETTER
            // Already writing because of an earlier note: keep going.
            active && target == AnoPose.WRITE_LETTER -> this to null
            else -> AutoWriting(active = false) to null
        }

    /** The note is finished ([sent] to the family or not, or failed). Returns the new state and a request, if any. */
    fun onNoteFinished(target: AnoPose, sent: Boolean): Pair<AutoWriting, AnoPose?> {
        val request = if (active && target == AnoPose.WRITE_LETTER) {
            if (sent) AnoPose.LETTER_DONE else AnoPose.IDLE
        } else {
            null
        }
        return AutoWriting(active = false) to request
    }
}
