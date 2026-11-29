package com.anohini.letter.family.photos

import com.anohini.letter.family.household.PhotoFields

/** The words sent with photos take at most this many characters (as the Firestore rules). */
const val PHOTO_NOTE_MAX_CHARS = 80

/** The sender's name takes at most this many characters (as the Firestore rules). */
const val SENDER_NAME_MAX_CHARS = 20

/**
 * A few words sent with photos, shown on the home terminal while the photo hangs, and the
 * name the sender typed ([from]; null: "From your family"). Both trimmed, never blank.
 */
data class PhotoNote(val text: String, val from: String?)

/** What the family typed on the sending screen, as shown in the fields (one line each, within the limits). */
data class PhotoNoteDraft(val message: String = "", val name: String = "")

/** After a send: the words are cleared for the next photo; the name stays. */
fun PhotoNoteDraft.clearingMessage(): PhotoNoteDraft = PhotoNoteDraft(name = name)

fun PhotoNoteDraft.withMessage(raw: String): PhotoNoteDraft = copy(message = limitOneLine(raw, PHOTO_NOTE_MAX_CHARS))

fun PhotoNoteDraft.withName(raw: String): PhotoNoteDraft = copy(name = limitOneLine(raw, SENDER_NAME_MAX_CHARS))

/** The note to write with the photos: none for a blank message; [PhotoNote.from] only with a name. */
fun PhotoNoteDraft.toPhotoNote(): PhotoNote? {
    val text = trimmedOrNull(message) ?: return null
    return PhotoNote(text = text, from = trimmedOrNull(name))
}

/** The optional fields of a photo document: `note` with words, `from` too with a name. */
fun photoNoteFields(note: PhotoNote?): Map<String, String> {
    if (note == null) return emptyMap()
    val from = note.from?.let { mapOf(PhotoFields.FROM to it) } ?: emptyMap()
    return mapOf(PhotoFields.NOTE to note.text) + from
}

/** "17 / 80" under the words field. */
fun photoNoteCounter(message: String): String = "${message.length} / $PHOTO_NOTE_MAX_CHARS"

/** [raw] trimmed, or null when it is null or blank (a name to remember, a note read back). */
fun trimmedOrNull(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

/** [raw] on one line (line breaks become spaces), at most [max] chars, never ending in half a surrogate pair. */
fun limitOneLine(raw: String, max: Int): String {
    val oneLine = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
    if (oneLine.length <= max) return oneLine
    val cut = oneLine.take(max)
    return if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut
}
