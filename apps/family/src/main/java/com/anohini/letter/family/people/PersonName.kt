package com.anohini.letter.family.people

import com.anohini.letter.family.photos.limitOneLine

/*
 * A person's name, by the home terminal's rules (kiosk `faces/FaceName.kt`): the terminal
 * registers a family phone's person under the same name for face naming in its on-device
 * notes, so the name must pass there too. Letters only (any script), with spaces, hyphens
 * and apostrophes; unique per home regardless of case.
 */

/** Longest accepted name, in characters (code points). Same as the kiosk and the rules. */
const val MAX_PERSON_NAME_LENGTH = 20

/** Letters (any script, with combining marks), spaces, hyphens and apostrophes only. */
private val ALLOWED_NAME = Regex("^[\\p{L}\\p{M} '\\u2019-]+$")
private val HAS_LETTER = Regex("\\p{L}")

/** The trimmed name when it is acceptable as a person's name, else null. */
fun personNameOrNull(raw: String): String? {
    val name = raw.trim()
    val length = name.codePointCount(0, name.length)
    return when {
        length !in 1..MAX_PERSON_NAME_LENGTH -> null
        !ALLOWED_NAME.matches(name) -> null
        !HAS_LETTER.containsMatchIn(name) -> null
        else -> name
    }
}

/** Names are unique per home regardless of case ("ken" is "Ken"). */
fun isSamePersonName(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

/** What the name field keeps of what was typed: one line, at most [MAX_PERSON_NAME_LENGTH] characters. */
fun personNameInput(raw: String): String = limitOneLine(raw, MAX_PERSON_NAME_LENGTH)
