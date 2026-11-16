package com.anohini.letter.family.digest

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.WeeklyDigest

class FakeDigestRepository : DigestRepository {
    /** (householdId, weekId) to digest. */
    var digests: Map<Pair<String, String>, WeeklyDigest> = emptyMap()
    var captions: List<CaptionEntry> = emptyList()
    var findFailure: Exception? = null
    var createFailure: Exception? = null
    /** Simulates another phone having written the digest just before us. */
    var digestAfterCreateFailure: WeeklyDigest? = null
    val captionQueries = mutableListOf<Long>()
    val created = mutableListOf<Triple<String, String, WeeklyDigest>>()

    override suspend fun find(householdId: String, weekId: String): WeeklyDigest? {
        findFailure?.let { throw it }
        return digests[householdId to weekId]
    }

    override suspend fun captionsSince(householdId: String, sinceMillis: Long): List<CaptionEntry> {
        captionQueries += sinceMillis
        return captions
    }

    override suspend fun create(householdId: String, weekId: String, digest: WeeklyDigest) {
        createFailure?.let { failure ->
            digestAfterCreateFailure?.let { digests = digests + ((householdId to weekId) to it) }
            throw failure
        }
        created += Triple(householdId, weekId, digest)
        digests = digests + ((householdId to weekId) to digest)
    }
}

class FakeDigestWriter : DigestWriter {
    var reply: String? = "The home seems calm this week."
    var failure: Exception? = null
    val prompts = mutableListOf<String>()

    override suspend fun write(prompt: String): String? {
        prompts += prompt
        failure?.let { throw it }
        return reply
    }
}
