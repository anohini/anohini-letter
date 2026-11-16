package com.anohini.letter.kiosk.household

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.security.SecureRandom
import java.util.Random

private val DEFAULT_RETRY_DELAYS_MILLIS = listOf(5_000L, 30_000L, 120_000L, 300_000L)

/** "Pair another phone" closes by itself after this long. */
const val EXTRA_PAIRING_TIMEOUT_MILLIS = 10 * 60 * 1000L

/** An open "Pair another phone" request: closes when the family count rises above [baselineCount]. */
private data class ExtraPairingRequest(val baselineCount: Int, val untilMillis: Long)

/**
 * Kiosk side of household pairing: sign in, find or create the household, and keep
 * a live pairing code on screen until a family member joins.
 *
 * "Pair another phone" ([requestExtraPairing]) shows a fresh code even after a family
 * member joined, until [dismissExtraPairing] (Done), [EXTRA_PAIRING_TIMEOUT_MILLIS],
 * or a new family member joins, whichever comes first.
 *
 * Runs until cancelled; failures are reported in [state] and retried with backoff.
 * Captioning never depends on this class.
 */
class HouseholdSession(
    private val auth: KioskAuth,
    private val repository: HouseholdRepository,
    private val store: HouseholdIdStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val random: Random = SecureRandom(),
    private val retryDelaysMillis: List<Long> = DEFAULT_RETRY_DELAYS_MILLIS,
    private val onFailure: (String, Throwable) -> Unit = { _, _ -> }
) {
    private val _state = MutableStateFlow(HouseholdState())
    val state: StateFlow<HouseholdState> = _state.asStateFlow()

    private val extraPairing = MutableStateFlow<ExtraPairingRequest?>(null)

    /** Ignored until the household is ready (there is nothing to pair with yet). */
    fun requestExtraPairing() {
        val current = _state.value
        if (current.householdId == null) return
        extraPairing.value = ExtraPairingRequest(
            baselineCount = current.familyMemberCount,
            untilMillis = clock() + EXTRA_PAIRING_TIMEOUT_MILLIS
        )
    }

    fun dismissExtraPairing() {
        extraPairing.value = null
    }

    suspend fun run() {
        var failures = 0
        while (true) {
            try {
                runOnce(onHouseholdReady = { failures = 0 })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("Household sync failed", e)
                _state.update { it.withError(describe(e)) }
                delay(retryDelaysMillis[failures.coerceAtMost(retryDelaysMillis.lastIndex)])
                failures++
            }
        }
    }

    private suspend fun runOnce(onHouseholdReady: () -> Unit) {
        val uid = auth.currentOrAnonymousUid()
        val householdId = findOrCreateHousehold(uid)
        _state.update { it.withHousehold(householdId) }
        onHouseholdReady()
        combine(repository.familyMemberCount(householdId).distinctUntilChanged(), extraPairing) { count, extra ->
            count to extra
        }.collectLatest { (count, extra) -> showPairing(householdId, uid, count, extra) }
    }

    /** Runs until cancelled by the next member count or extra pairing change. */
    private suspend fun showPairing(householdId: String, uid: String, count: Int, extra: ExtraPairingRequest?) {
        _state.update { it.withFamilyCount(count) }
        if (extra != null && count > extra.baselineCount) {
            // A new phone joined: close "Pair another phone". The flow re-emits without it.
            extraPairing.compareAndSet(extra, null)
            return
        }
        _state.update { it.withExtraPairing(extra != null) }
        when {
            extra != null -> {
                withTimeoutOrNull(extra.untilMillis - clock()) { keepPairingCodeFresh(householdId, uid) }
                extraPairing.compareAndSet(extra, null)
            }
            count == 0 -> keepPairingCodeFresh(householdId, uid)
            else -> _state.update { it.withPairingCodeHidden() }
        }
    }

    private suspend fun findOrCreateHousehold(uid: String): String {
        store.load()?.takeIf { it.kioskUid == uid }?.let { return it.householdId }
        val householdId = repository.createHousehold(uid)
        store.save(StoredHousehold(kioskUid = uid, householdId = householdId))
        return householdId
    }

    /** Issues codes until cancelled (a family member joined, Done, timeout, or shutdown). */
    private suspend fun keepPairingCodeFresh(householdId: String, uid: String) {
        var current: PairingCode? = null
        try {
            while (true) {
                val next = issuePairingCode(
                    nextCode = { newPairingCode(clock(), random) },
                    tryCreate = { repository.createPairingCode(householdId, uid, it) }
                )
                current?.let { repository.deletePairingCode(it.code) }
                current = next
                _state.update { it.withPairingCode(next) }
                delay(next.millisUntilRefresh(clock()))
            }
        } finally {
            // Non-suspending, so it runs even while cancelling.
            current?.let { repository.deletePairingCode(it.code) }
        }
    }

    private fun describe(error: Exception): String =
        listOfNotNull(error.javaClass.simpleName, error.message).joinToString(": ")
}
