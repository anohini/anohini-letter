package com.anohini.letter.family.people

import kotlinx.coroutines.flow.Flow

/**
 * Firestore access to a home's people and their portraits. Each write carries exactly the
 * keys the rules allow. Implementations throw only `RemoteFailure`.
 */
interface PeopleRepository {
    /** The home's people, live, in the order they were added ([inAddedOrder]). Fails with a `RemoteFailure` when the listener breaks. */
    fun people(householdId: String): Flow<List<Person>>

    /** The home's portraits, live. Fails with a `RemoteFailure` when the listener breaks. */
    fun portraits(householdId: String): Flow<List<Portrait>>

    /** The uid of the home's terminal (`households/{id}.kioskUid`), or null when it is not there. */
    suspend fun kioskUid(householdId: String): String?

    /** Creates `people/{new ID}` with [name], the [face] JPEG and consent; returns the new ID. */
    suspend fun addPerson(householdId: String, name: String, face: ByteArray): String

    /** Creates or replaces `portraits/{personId}`. */
    suspend fun savePortrait(householdId: String, portrait: Portrait)

    /** Deletes `people/{personId}` and `portraits/{personId}` in one batched write, both or neither. */
    suspend fun removePerson(householdId: String, personId: String)
}
