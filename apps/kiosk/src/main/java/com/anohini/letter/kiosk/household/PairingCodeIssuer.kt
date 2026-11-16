package com.anohini.letter.kiosk.household

const val MAX_PAIRING_CODE_ATTEMPTS = 5

class PairingCodeUnavailableException(attempts: Int) :
    IllegalStateException("No free pairing code after $attempts attempts.")

/**
 * Issues a fresh code, retrying with a new random code when [tryCreate] reports
 * the code is taken (returns false). Any other failure is thrown immediately.
 */
suspend fun issuePairingCode(
    nextCode: () -> PairingCode,
    tryCreate: suspend (PairingCode) -> Boolean,
    maxAttempts: Int = MAX_PAIRING_CODE_ATTEMPTS
): PairingCode {
    repeat(maxAttempts) {
        val candidate = nextCode()
        if (tryCreate(candidate)) return candidate
    }
    throw PairingCodeUnavailableException(maxAttempts)
}
