package com.anohini.letter.kiosk.pipeline

import kotlin.coroutines.cancellation.CancellationException

/**
 * One way to produce a result, e.g. a specific on-device model or the cloud model.
 * Only [onDevice] tiers are subject to the cooldown; cloud tiers are always tried.
 */
class GenerationTier<T>(
    val name: String,
    val onDevice: Boolean,
    val generate: suspend () -> T
)

/**
 * Tries [GenerationTier]s in order and returns the first success.
 *
 * - A failing on-device tier is put on [cooldown] and skipped until it expires, unless
 *   [shouldCooldown] rejects the error (e.g. the app was not in the foreground): such a
 *   failure still falls through to the next tier but is not remembered.
 * - If every tier would be skipped (e.g. privacy-first, no cloud tier, all on-device
 *   tiers cooling down), all tiers are tried anyway rather than failing with nothing.
 * - Cancellation is rethrown immediately and never counts as a tier failure.
 * - If every tried tier fails, the last error is thrown.
 */
class TieredGeneration(
    private val cooldown: TierCooldown,
    private val shouldCooldown: (Throwable) -> Boolean = { true },
    private val onTierFailure: (tierName: String, error: Throwable) -> Unit = { _, _ -> }
) {
    suspend fun <T> run(tiers: List<GenerationTier<T>>): T {
        require(tiers.isNotEmpty()) { "At least one generation tier is required" }
        var lastError: Throwable? = null
        for (tier in eligible(tiers)) {
            try {
                val result = tier.generate()
                if (tier.onDevice) cooldown.markSucceeded(tier.name)
                return result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (tier.onDevice && shouldCooldown(e)) cooldown.markFailed(tier.name)
                onTierFailure(tier.name, e)
                lastError = e
            }
        }
        throw checkNotNull(lastError)
    }

    private fun <T> eligible(tiers: List<GenerationTier<T>>): List<GenerationTier<T>> {
        val available = tiers.filter { !it.onDevice || !cooldown.isCoolingDown(it.name) }
        return available.ifEmpty { tiers }
    }
}
