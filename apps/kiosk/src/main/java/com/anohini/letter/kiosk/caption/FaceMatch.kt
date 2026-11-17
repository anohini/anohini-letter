package com.anohini.letter.kiosk.caption

/**
 * Match question for the on-device collage (see [faceCollageLayout]): the room on top,
 * labelled reference faces of registered household members below. Only ever used on
 * on-device tiers. A separate step because one combined match-and-caption prompt always
 * answered "someone" on the Pixel 10 Pro (2026-11-17), while this question named people.
 */
internal fun faceMatchPrompt(names: List<String>): String {
    require(names.isNotEmpty()) { "At least one registered name is required" }
    return "The bottom strip shows labelled reference faces: ${names.joinToString(", ")}. " +
        "Look at the face of each person in the top photo and compare it with each reference " +
        "face (glasses, hair, face shape). Which reference people are in the top photo? " +
        "Answer with only their names separated by commas, or NONE if no reference person " +
        "is in the top photo."
}

/**
 * The registered names found in the model's match [answer]: case-insensitive whole-word
 * matches against [registeredNames] only, so an invented name is never accepted.
 * Registry spelling and order are kept, without duplicates. Longer names are matched
 * first so "Mary Ann" does not also count as "Ann". NONE, blank, or anything else
 * yields an empty list.
 */
internal fun parseMatchedNames(answer: String?, registeredNames: List<String>): List<String> {
    if (answer.isNullOrBlank()) return emptyList()
    val candidates = registeredNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    val (matched, _) = candidates
        .sortedByDescending { it.length }
        .fold(emptySet<String>() to answer) { (found, remaining), name ->
            val regex = wholeWord(name)
            if (regex.containsMatchIn(remaining)) {
                (found + name) to regex.replace(remaining, " ")
            } else {
                found to remaining
            }
        }
    return candidates.filter { it in matched }
}

private fun wholeWord(name: String): Regex =
    Regex("(?<![\\p{L}\\p{N}])${Regex.escape(name)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
