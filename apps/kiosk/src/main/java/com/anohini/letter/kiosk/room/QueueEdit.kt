package com.anohini.letter.kiosk.room

/** What to do with the item after the current one in the player playlist (NONE: nothing queued). */
enum class NextEdit { KEEP, APPEND, REPLACE, NONE }

/**
 * Brings a playlist to exactly [current item, next]: drop [dropPlayed] items before the
 * current one, apply [next] at the position after it, then drop [dropExtra] items after that.
 */
data class QueueEdit(val dropPlayed: Int, val next: NextEdit, val dropExtra: Int)

/**
 * The edit that turns [ids] (playing [currentIndex]) into [current, [nextId]], or into
 * just [current] when [nextId] is null (she rests after the current clip).
 */
fun queueEdit(ids: List<String>, currentIndex: Int, nextId: String?): QueueEdit {
    val upcoming = ids.drop(currentIndex + 1)
    if (nextId == null) return QueueEdit(dropPlayed = currentIndex, next = NextEdit.NONE, dropExtra = upcoming.size)
    val next = when (upcoming.firstOrNull()) {
        null -> NextEdit.APPEND
        nextId -> NextEdit.KEEP
        else -> NextEdit.REPLACE
    }
    return QueueEdit(dropPlayed = currentIndex, next = next, dropExtra = (upcoming.size - 1).coerceAtLeast(0))
}
