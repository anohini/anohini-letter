package com.anohini.letter.kiosk.pipeline

/** A failing on-device model is skipped for this long before it is tried again. */
const val ON_DEVICE_TIER_COOLDOWN_MILLIS = 30L * 60L * 1000L

/**
 * Remembers which generation tiers failed recently, keyed by tier name.
 *
 * One instance is shared by captioning and the change check: an AICore failure
 * applies to both, so neither should pay the failing model's latency again.
 */
class TierCooldown(
    private val cooldownMillis: Long = ON_DEVICE_TIER_COOLDOWN_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private var failedAtMillis: Map<String, Long> = emptyMap()

    @Synchronized
    fun isCoolingDown(tierName: String): Boolean {
        val failedAt = failedAtMillis[tierName] ?: return false
        return clock() - failedAt < cooldownMillis
    }

    @Synchronized
    fun markFailed(tierName: String) {
        failedAtMillis = failedAtMillis + (tierName to clock())
    }

    @Synchronized
    fun markSucceeded(tierName: String) {
        failedAtMillis = failedAtMillis - tierName
    }

    /**
     * Forgets every failure, e.g. when the kiosk comes back to the foreground: failures
     * seen while it was in the background say nothing about the models now.
     */
    @Synchronized
    fun clear() {
        failedAtMillis = emptyMap()
    }
}
