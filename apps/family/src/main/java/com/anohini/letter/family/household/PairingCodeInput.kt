package com.anohini.letter.family.household

/** Same length as the kiosk's code and the `^[0-9]{6}$` check in the security rules. */
const val PAIRING_CODE_LENGTH = 6

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

/**
 * Turns what the user typed into the code the rules accept, or null.
 * Accepts the grouped form shown on the home terminal ("123 456").
 */
fun normalizePairingCode(raw: String): String? {
    val compact = raw.filterNot { it.isWhitespace() }
    return compact.takeIf { it.length == PAIRING_CODE_LENGTH && it.all(Char::isAsciiDigit) }
}

/** For the text field: digits only, at most [PAIRING_CODE_LENGTH]. Pasting "123 456" works. */
fun sanitizePairingCodeInput(raw: String): String =
    raw.filter(Char::isAsciiDigit).take(PAIRING_CODE_LENGTH)
