package com.anohini.letter.family.digest

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.household.CaptionFields
import com.anohini.letter.family.household.DigestFields
import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.FirestorePaths
import com.anohini.letter.family.household.firebaseCall
import com.anohini.letter.family.household.toMillis
import com.anohini.letter.family.timeline.captionEntryOrNull
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.util.Date

/** Upper bound on notes read for one digest (the kiosk sends at most ~6 an hour). */
const val DIGEST_CAPTION_QUERY_LIMIT = 1_200L

/** `households/{id}/digests/{weekId}` and the caption query that feeds it. */
class FirestoreDigestRepository(
    private val auth: FamilyAuth,
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : DigestRepository {

    private val db by lazy { firestore() }

    override suspend fun find(householdId: String, weekId: String): WeeklyDigest? = firebaseCall {
        val snapshot = household(householdId).collection(FirestorePaths.DIGESTS).document(weekId).get().await()
        if (snapshot.exists()) digestOrNull(snapshot.data.orEmpty()) else null
    }

    override suspend fun captionsSince(householdId: String, sinceMillis: Long): List<CaptionEntry> = firebaseCall {
        household(householdId).collection(FirestorePaths.CAPTIONS)
            .whereGreaterThanOrEqualTo(CaptionFields.CAPTURED_AT, Timestamp(Date(sinceMillis)))
            .orderBy(CaptionFields.CAPTURED_AT, Query.Direction.ASCENDING)
            .limit(DIGEST_CAPTION_QUERY_LIMIT)
            .get()
            .await()
            .documents
            .mapNotNull { doc -> captionEntryOrNull(doc.id, doc.data.orEmpty()) }
    }

    override suspend fun create(householdId: String, weekId: String, digest: WeeklyDigest) {
        firebaseCall {
            val uid = auth.currentOrAnonymousUid()
            // Exactly the keys the rules allow for a digest.
            household(householdId).collection(FirestorePaths.DIGESTS).document(weekId)
                .set(
                    mapOf(
                        DigestFields.SUMMARY to digest.summaryText,
                        DigestFields.WEEK_START to Timestamp(Date(digest.weekStartMillis)),
                        DigestFields.CAPTION_COUNT to digest.captionCount,
                        DigestFields.SOURCE to DigestFields.SOURCE_IN_CLOUD,
                        DigestFields.CREATED_AT to FieldValue.serverTimestamp(),
                        DigestFields.CREATED_BY to uid
                    )
                )
                .await()
        }
    }

    private fun household(householdId: String) =
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
}

/** A stored digest document, or null when it cannot be shown. */
fun digestOrNull(data: Map<String, Any?>): WeeklyDigest? {
    val summary = (data[DigestFields.SUMMARY] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val weekStart = (data[DigestFields.WEEK_START] as? Timestamp)?.toMillis() ?: return null
    val count = (data[DigestFields.CAPTION_COUNT] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
    return WeeklyDigest(weekStartMillis = weekStart, summaryText = summary, captionCount = count)
}
