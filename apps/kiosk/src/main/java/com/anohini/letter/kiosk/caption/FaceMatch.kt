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

/** Item separators in a match answer: commas and the word "and" (e.g. "A, B, and C"). */
private val NAME_SEPARATOR = Regex("\\s*,\\s*(?:and\\s+)?|\\s+and\\s+", RegexOption.IGNORE_CASE)

/** Trailing punctuation dropped from the whole answer, e.g. "Kanata." */
private val TRAILING_PUNCTUATION = charArrayOf('.', '!', '?')

private const val NONE_ANSWER = "NONE"

/**
 * The registered names in the model's match [answer]. Strict: after trimming and dropping
 * trailing punctuation, the answer must be NONE (any case) or a list separated by commas
 * or "and" in which EVERY item equals a name in [registeredNames], ignoring case. Any other
 * item, or a sentence ("I can't hide ..."), yields an empty list, so an invented or
 * mis-read name is never accepted. Registry spelling and order are kept, without duplicates.
 */
internal fun parseMatchedNames(answer: String?, registeredNames: List<String>): List<String> {
    val normalized = answer?.trim()?.trimEnd(*TRAILING_PUNCTUATION)?.trim().orEmpty()
    if (normalized.isEmpty() || normalized.equals(NONE_ANSWER, ignoreCase = true)) return emptyList()
    val candidates = registeredNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    val byKey = candidates.associateBy { it.lowercase() }
    val items = normalized.split(NAME_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
    if (items.isEmpty()) return emptyList()
    val matched = items.map { byKey[it.lowercase()] ?: return emptyList() }.toSet()
    return candidates.filter { it in matched }
}
