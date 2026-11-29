package com.anohini.letter.kiosk.caption

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource

/** The route of a note Ano wrote on this terminal, and when it was captured. Never its text. */
data class WrittenNoteRoute(val source: CaptionSource, val atMillis: Long)

/** The route of [this] note, for [LastNoteRouteStore]. */
fun CaptionEntry.writtenRoute(): WrittenNoteRoute = WrittenNoteRoute(source = source, atMillis = capturedAtMillis)

/**
 * Remembers on the device the route of the last note written on this terminal, so the
 * patch under the room clock shows it from the start after a restart, until the next note
 * replaces it. Holds the route and its time only, never the note's text or the picture.
 */
interface LastNoteRouteStore {
    /** The last note's route from an earlier run, or null if none was ever written. */
    fun load(): WrittenNoteRoute?

    /** [route] is the route of the note just written. */
    fun save(route: WrittenNoteRoute)
}

/**
 * Reads a stored route back: null unless [sourceName] names a [CaptionSource] and the time
 * ([atMillis]) was stored with it, so a missing or damaged entry shows nothing, never a guess.
 */
fun decodeWrittenRoute(sourceName: String?, atMillis: Long?): WrittenNoteRoute? {
    val source = CaptionSource.entries.firstOrNull { it.name == sourceName } ?: return null
    return atMillis?.let { WrittenNoteRoute(source = source, atMillis = it) }
}
