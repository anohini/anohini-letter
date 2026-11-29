package com.anohini.letter.kiosk.caption

private val WHITESPACE = Regex("\\s+")

/** Lazily matches up to the first '.', '!' or '?' that ends a sentence. */
private val FIRST_SENTENCE = Regex("^(.*?[.!?])(?=\\s|$)")

/**
 * Normalizes raw model output into one timeline sentence.
 *
 * Trims, collapses all whitespace (including newlines) to single spaces, keeps
 * only the first sentence, removes asides about clothing or appearance ([withoutAppearance]),
 * and returns null when nothing meaningful remains. Whether the caption may be kept at all
 * is [isOffLimitsCaption].
 */
fun cleanCaption(raw: String?): String? {
    if (raw == null) return null
    val collapsed = raw.trim().replace(WHITESPACE, " ")
    val sentence = FIRST_SENTENCE.find(collapsed)?.groupValues?.get(1) ?: collapsed
    return withoutAppearance(sentence).takeIf { text -> text.any { it.isLetterOrDigit() } }
}
