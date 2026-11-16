package com.anohini.letter.kiosk.household

import java.security.SecureRandom
import java.util.Random

const val PAIRING_CODE_LENGTH = 6

/** A code is valid for 10 minutes (the security rules cap expiry at 15). */
const val PAIRING_CODE_TTL_MILLIS = 10 * 60 * 1000L

/** A new code replaces the old one this long before expiry, so nobody types a dying code. */
const val PAIRING_CODE_REFRESH_MARGIN_MILLIS = 30 * 1000L

private const val PAIRING_CODE_SPACE = 1_000_000

/** A 6-digit code the family app enters to join this kiosk's household. */
data class PairingCode(
    val code: String,
    val expiresAtMillis: Long
) {
    init {
        require(isValidPairingCode(code)) { "A pairing code must be $PAIRING_CODE_LENGTH digits." }
    }

    fun isExpired(nowMillis: Long): Boolean = nowMillis >= expiresAtMillis

    fun millisUntilRefresh(
        nowMillis: Long,
        marginMillis: Long = PAIRING_CODE_REFRESH_MARGIN_MILLIS
    ): Long = (expiresAtMillis - marginMillis - nowMillis).coerceAtLeast(0L)

    /** "123 456": two groups of three are easier to read across a room. */
    val displayText: String
        get() = "${code.take(3)} ${code.drop(3)}"
}

fun isValidPairingCode(code: String): Boolean =
    code.length == PAIRING_CODE_LENGTH && code.all { it in '0'..'9' }

/** Uniform 6-digit code. Production callers pass a [SecureRandom]. */
fun generatePairingCode(random: Random): String =
    random.nextInt(PAIRING_CODE_SPACE).toString().padStart(PAIRING_CODE_LENGTH, '0')

fun newPairingCode(
    nowMillis: Long,
    random: Random,
    ttlMillis: Long = PAIRING_CODE_TTL_MILLIS
): PairingCode = PairingCode(generatePairingCode(random), nowMillis + ttlMillis)
