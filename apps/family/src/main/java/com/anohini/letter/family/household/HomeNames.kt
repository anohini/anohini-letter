package com.anohini.letter.family.household

import com.anohini.letter.family.photos.trimmedOrNull

/*
 * The words around a home's name, as the family set it on this phone ("Mom").
 * iOS: `HomeNames.swift`.
 */

/** The chips under "Who lives there?" when pairing. */
val QUICK_HOME_NAMES: List<String> = listOf("Mom", "Dad", "Grandma", "Grandpa")

/** The pairing screen's line above the code boxes. */
const val PAIRING_PROMPT = "Type the code from\nthe home screen."

/** Above the name field when pairing. */
const val WHO_LIVES_THERE_LABEL = "Who lives there?"

/** "Mom's", "Grandparents'". */
fun possessive(name: String): String = if (name.endsWith("s")) "$name'" else "$name's"

/** The pairing button: "Pair with Mom's home", or "Pair with this home" without a name. */
fun pairButtonLabel(labelInput: String): String =
    trimmedOrNull(labelInput)?.let { "Pair with ${possessive(it)} home" } ?: "Pair with this home"

/** TalkBack for the "..." on a detail and the settings sheet: "Mom's settings". */
fun homeSettingsLabel(label: String): String = "${possessive(label)} settings"
