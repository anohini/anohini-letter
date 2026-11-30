package com.anohini.letter.kiosk.people

import kotlinx.coroutines.flow.Flow

/**
 * A write Firestore has already applied locally (so later reads and writes of this terminal
 * see it, in order) and is sending to the server. [await] suspends until the server
 * confirms it (offline: until it is back online) and throws if the server refuses it.
 */
fun interface PendingWrite {
    suspend fun await()
}

/**
 * `households/{h}/people` and `households/{h}/portraits` (people-spec, "Firestore"). Writes
 * return as soon as they are applied locally ([PendingWrite]), so a caller can start them in
 * order under a lock and wait for the server outside it.
 */
interface PeopleRepository {
    /** The home's list, again on every change (also when a cached read becomes a server read). Closes with an error. */
    fun people(householdId: String): Flow<PeopleSnapshot>

    /** The home's portraits, as [people]. */
    fun portraits(householdId: String): Flow<PortraitsSnapshot>

    /** A new person id (a Firestore auto id); nothing is written. */
    fun newPersonId(householdId: String): String

    /** Writes `people/{personId}` (creates or replaces it): [name], [faceJpeg] as base64, consent. */
    suspend fun savePerson(householdId: String, personId: String, name: String, faceJpeg: ByteArray): PendingWrite

    /** Deletes `portraits/{personId}` and `people/{personId}` together. */
    suspend fun deletePerson(householdId: String, personId: String): PendingWrite

    /** Writes `portraits/{personId}` (creates or replaces it) with the image [model] drew. */
    suspend fun savePortrait(householdId: String, personId: String, jpeg: ByteArray, model: String): PendingWrite
}
