package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.faces.RegisteredPeople
import com.anohini.letter.kiosk.faces.isSameFaceName
import com.anohini.letter.kiosk.faces.sanitizeFaceName

private const val FIELD_SEPARATOR = '\t'
private const val STATE_IN = "in"
private const val STATE_WITHDRAWN = "withdrawn"

/**
 * This terminal's note of who is in Ano's pictures: the registered [name] whose picture
 * character this terminal drew into `character/main`. Kept on the terminal only, never in
 * Firestore. [withdrawn]: they were forgotten (consent withdrawn) and their drawing is
 * still to be deleted; it is deleted at the next check if the first try failed.
 */
data class PictureMark(val name: String, val withdrawn: Boolean = false)

/** What a check of `character/main` means for the mark. */
enum class MarkStep {
    KEEP,

    /** This terminal's drawing is gone (removed or replaced elsewhere): only the note goes. */
    CLEAR,

    /** Consent withdrawn: delete this terminal's drawing, then the note. */
    DELETE
}

/** A new drawing of [name] is stored: the mark moves to them, whoever had it before. */
fun markFor(name: String): PictureMark = PictureMark(name)

/** Forgetting [name]: their mark is withdrawn; anyone else's mark (or none) stays as it is. */
fun PictureMark?.forgetting(name: String): PictureMark? =
    if (this != null && !withdrawn && isSameFaceName(this.name, name)) copy(withdrawn = true) else this

/**
 * The step after reading `character/main`. [ownCharacter]: it exists and this terminal
 * wrote it. A mark for someone no longer registered counts as withdrawn. Without a mark,
 * nothing is ever deleted (a family-made character is the family's).
 */
fun markStep(mark: PictureMark?, people: RegisteredPeople, ownCharacter: Boolean): MarkStep = when {
    mark == null -> MarkStep.KEEP
    !ownCharacter -> MarkStep.CLEAR
    mark.withdrawn || people.find(mark.name) == null -> MarkStep.DELETE
    else -> MarkStep.KEEP
}

/** The registered name the People panel shows as in the pictures; null when nobody (or withdrawn). */
fun shownInPictures(mark: PictureMark?, people: RegisteredPeople): String? =
    mark?.takeIf { !it.withdrawn }?.let { people.find(it.name)?.name }

/** One line: state, tab, name. Names never contain tabs or newlines. */
fun PictureMark.serialize(): String = "${if (withdrawn) STATE_WITHDRAWN else STATE_IN}$FIELD_SEPARATOR$name"

/** Lenient: anything malformed, or a name that is not a valid face name, is no mark. */
fun parsePictureMark(text: String): PictureMark? {
    val parts = text.trimEnd('\n', '\r').split(FIELD_SEPARATOR)
    if (parts.size != 2) return null
    val withdrawn = when (parts[0]) {
        STATE_IN -> false
        STATE_WITHDRAWN -> true
        else -> return null
    }
    val name = sanitizeFaceName(parts[1]) ?: return null
    return PictureMark(name, withdrawn)
}
