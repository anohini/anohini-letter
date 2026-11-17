package com.anohini.letter.kiosk.faces

/** Longest accepted name, in characters (code points). */
const val MAX_FACE_NAME_LENGTH = 20

/** Letters (any script, with combining marks), spaces, hyphens and apostrophes only. */
private val ALLOWED_NAME = Regex("^[\\p{L}\\p{M} '\\u2019-]+$")
private val HAS_LETTER = Regex("\\p{L}")

/**
 * Returns the trimmed name if it is acceptable as a household member's name, else null.
 *
 * The name goes into the on-device caption prompt and onto the collage label, so it is
 * kept to plain letters: no digits, quotes, punctuation or control characters.
 */
fun sanitizeFaceName(raw: String): String? {
    val name = raw.trim()
    val length = name.codePointCount(0, name.length)
    return when {
        length !in 1..MAX_FACE_NAME_LENGTH -> null
        !ALLOWED_NAME.matches(name) -> null
        !HAS_LETTER.containsMatchIn(name) -> null
        else -> name
    }
}

/** Registered names are unique regardless of case ("hide" replaces "Hide"). */
fun isSameFaceName(a: String, b: String): Boolean = a.equals(b, ignoreCase = true)

/**
 * Debug sample import: "hide.jpg" -> "Hide", "mary_jane.jpg" -> "Mary Jane".
 * Returns null when the result is not a valid name.
 */
fun sampleFaceName(fileName: String): String? {
    val base = fileName.substringBeforeLast('.').replace('_', ' ')
    val capitalised = base.split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { it.titlecase() }
    }
    return sanitizeFaceName(capitalised)
}
