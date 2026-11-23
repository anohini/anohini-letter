package com.anohini.letter.kiosk.room.nihi

/**
 * The mailbox on Ano's desk (docs/decisions.md, "The postal cat collects Ano's letters"):
 * the [letters] she has posted that Nihi has not collected yet, and when he is due to
 * collect them ([dueAtMillis], on the runner's clock; null exactly when it is empty).
 *
 * The first letter in an empty box sets the due time (the mailbox tells the post office);
 * letters posted after it go in the same visit and do not move it. Immutable.
 */
data class NihiMailbox(val letters: Int = 0, val dueAtMillis: Long? = null) {

    init {
        require(letters >= 0) { "Letters cannot be negative" }
        require((letters == 0) == (dueAtMillis == null)) { "Letters need a due time, and only letters have one" }
    }

    /** True when no letter waits for Nihi. */
    val isEmpty: Boolean get() = letters == 0

    /** A letter is posted at [nowMillis]; the first one in the box makes Nihi due [delayMillis] later. */
    fun posted(nowMillis: Long, delayMillis: Long): NihiMailbox =
        NihiMailbox(letters = letters + 1, dueAtMillis = dueAtMillis ?: (nowMillis + delayMillis))

    /** Nihi has taken every letter out. */
    fun collected(): NihiMailbox = NihiMailbox()

    /** True when letters wait and their due time has come at [nowMillis]. */
    fun isDue(nowMillis: Long): Boolean = dueAtMillis != null && nowMillis >= dueAtMillis

    /** Debug: the letters are due by [nowMillis] at the latest (never later than before); an empty box stays empty. */
    fun dueBy(nowMillis: Long): NihiMailbox {
        val due = dueAtMillis ?: return this
        return copy(dueAtMillis = minOf(due, nowMillis))
    }
}
