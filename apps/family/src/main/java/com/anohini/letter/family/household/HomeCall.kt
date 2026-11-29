package com.anohini.letter.family.household

import com.anohini.letter.family.photos.trimmedOrNull

/*
 * "Call Mom" (owner, 2026-11-29): each home's phone number, typed when pairing or in the
 * home's settings and kept on this phone only (never in Firestore). Call with a number opens
 * the phone's own dialer (ACTION_DIAL, no CALL_PHONE permission); without one, the settings
 * open at the number field. iOS: `HomeCall.swift`.
 */

/** A phone number takes at most this many characters. */
const val PHONE_NUMBER_MAX_CHARS = 24

/** Under the number field. */
const val PHONE_KEPT_TEXT = "Kept on this phone only."

private const val PHONE_SYMBOLS = "+-() "

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

/** What the number field keeps of what was typed: digits, "+", "-", "(", ")" and spaces, at most [PHONE_NUMBER_MAX_CHARS]. */
fun phoneNumberInput(raw: String): String =
    raw.filter { it.isAsciiDigit() || it in PHONE_SYMBOLS }.take(PHONE_NUMBER_MAX_CHARS)

/** Each home's number, kept on this phone only. */
interface PhoneNumberStore {
    suspend fun load(householdId: String): String?

    /** Keeps [number]; null or blank forgets it. */
    suspend fun save(householdId: String, number: String?)
}

/** [PhoneNumberStore] over a [KeyValueStorage], one key per home. */
class KeyValuePhoneNumberStore(private val storage: KeyValueStorage) : PhoneNumberStore {

    override suspend fun load(householdId: String): String? = trimmedOrNull(storage.string(key(householdId)))

    override suspend fun save(householdId: String, number: String?) {
        val kept = trimmedOrNull(number)
        if (kept == null) storage.remove(key(householdId)) else storage.set(key(householdId), kept)
    }

    companion object {
        fun key(householdId: String): String = "phone.$householdId"
    }
}

/** What "Call" does. */
sealed interface CallAction {
    /** Opens the phone's dialer with this `tel:` URI. */
    data class Dial(val uri: String) : CallAction

    /** No number yet: the home's settings, at the number field. */
    data object AskForNumber : CallAction
}

fun callAction(storedNumber: String?): CallAction =
    storedNumber?.let(::telUri)?.let { CallAction.Dial(it) } ?: CallAction.AskForNumber

/** A phone number as a `tel:` URI: its digits, with a leading "+" kept; null when no digit is left. */
fun telUri(number: String): String? {
    val trimmed = number.trim()
    val digits = trimmed.filter { it.isAsciiDigit() }
    if (digits.isEmpty()) return null
    return "tel:${if (trimmed.startsWith("+")) "+" else ""}$digits"
}

/** "Call Mom". */
fun callLabel(label: String): String = "Call $label"

/** "Mom's number for Call". */
fun phoneFieldLabel(label: String): String = "${possessive(label)} number for Call"
