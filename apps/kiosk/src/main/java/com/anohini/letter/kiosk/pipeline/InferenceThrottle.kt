package com.anohini.letter.kiosk.pipeline

/**
 * Allows at most one inference attempt per [intervalMillis].
 *
 * Counts attempts, not successes: a failed caption (BUSY, BACKGROUND_USE_BLOCKED,
 * network errors) still uses up the slot, so failures can never cause retry loops.
 * Denied calls do not move the window.
 */
class InferenceThrottle(
    private val intervalMillis: Long,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private var lastAttemptAtMillis: Long? = null

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        val last = lastAttemptAtMillis
        if (last != null && now - last < intervalMillis) return false
        lastAttemptAtMillis = now
        return true
    }
}
