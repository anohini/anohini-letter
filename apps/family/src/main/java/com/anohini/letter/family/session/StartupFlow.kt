package com.anohini.letter.family.session

import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.HomeStore
import com.anohini.letter.family.household.Membership
import com.anohini.letter.family.household.PairingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Where the app opens: the signed-in uid and the homes that still have it as a member (none: pairing). */
data class StartupResult(val uid: String, val homes: HomeList)

/**
 * Signs in, then checks every stored home: a home whose membership is gone (denied or
 * missing) is forgotten; a home that cannot be checked now (offline, any other failure) is
 * kept, and its listeners report the connection. The kept homes are saved back when some
 * were forgotten. Sign-in failures are thrown. iOS: `StartupFlow.swift`.
 */
class StartupFlow(
    private val auth: FamilyAuth,
    private val repository: PairingRepository,
    private val store: HomeStore
) {
    suspend fun resolve(): StartupResult {
        val uid = auth.currentOrAnonymousUid()
        val stored = store.load(uid)
        if (stored.isEmpty) return StartupResult(uid, stored)
        val gone = coroutineScope {
            stored.homes.map { home -> async { home.householdId.takeIf { isGone(it, uid) } } }.awaitAll()
        }.filterNotNull().toSet()
        if (gone.isEmpty()) return StartupResult(uid, stored)
        val kept = stored.keeping(stored.homes.map { it.householdId }.toSet() - gone)
        store.save(uid, kept)
        return StartupResult(uid, kept)
    }

    private suspend fun isGone(householdId: String, uid: String): Boolean =
        try {
            repository.membership(householdId, uid) == Membership.NOT_MEMBER
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
}
