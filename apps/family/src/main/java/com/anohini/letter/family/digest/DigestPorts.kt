package com.anohini.letter.family.digest

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.WeeklyDigest

/** Firestore access for the weekly digest. Implementations throw only `RemoteFailure`. */
interface DigestRepository {
    /** `digests/{weekId}`, or null when it does not exist yet. */
    suspend fun find(householdId: String, weekId: String): WeeklyDigest?

    /** Captions captured at or after [sinceMillis] (text, time, and source only). */
    suspend fun captionsSince(householdId: String, sinceMillis: Long): List<CaptionEntry>

    /** Creates `digests/{weekId}`; denied if it already exists (the rules allow no update). */
    suspend fun create(householdId: String, weekId: String, digest: WeeklyDigest)
}

/** The cloud model that writes the summary from caption text. */
interface DigestWriter {
    /** The model's reply, or null if it returned no text. */
    suspend fun write(prompt: String): String?
}
