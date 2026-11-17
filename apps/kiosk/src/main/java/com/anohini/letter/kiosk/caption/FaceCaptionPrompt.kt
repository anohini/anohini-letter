package com.anohini.letter.kiosk.caption

/**
 * Prompt for the on-device collage (see [faceCollageLayout]): the room on top, labelled
 * reference faces of registered household members below. Only ever used on on-device
 * tiers; the cloud tier gets the plain frame and [CAPTION_PROMPT].
 *
 * Keeps every rule of [CAPTION_PROMPT] (one non-assertive sentence, no ages, no medical
 * or safety judgments, a home not a care facility). A name is used only on a clear
 * match, with soft wording; everyone else stays "someone".
 */
fun faceCaptionPrompt(names: List<String>): String {
    require(names.isNotEmpty()) { "At least one registered name is required" }
    val nameList = quotedList(names)
    val example = names.first()
    return "This image has two parts. The top part is a camera view of a room in a family home. " +
        "The bottom strip shows reference photos of registered household members, each labelled " +
        "with a name: $nameList. " +
        "Describe only the top part: write exactly one short sentence in English about what is " +
        "happening there, for a family timeline. " +
        "If a person in the top part clearly matches one of the reference faces, refer to them by " +
        "that exact name with soft wording, such as \"$example seems to be ...\". " +
        "If you are not sure, or the person does not match, refer to them only as \"someone\" " +
        "or \"a person\". Never use any other name. " +
        "Never describe the bottom strip, and never mention reference photos, labels, or the strip. " +
        "Do not assert: use non-assertive phrasing such as \"Someone seems to be ...\". " +
        "Never mention ages or age words such as young, old, elderly, child, or kid. " +
        "Never make medical, health, or safety judgments. " +
        "The place is a home: never call it a hospital, clinic, or care facility, " +
        "and never mention medical equipment. " +
        "If nobody is visible in the top part, briefly say what the room seems like."
}

/** "A", "A" and "B", "A", "B" and "C". */
private fun quotedList(names: List<String>): String {
    val quoted = names.map { "\"$it\"" }
    return if (quoted.size == 1) quoted.single() else quoted.dropLast(1).joinToString(", ") + " and " + quoted.last()
}
