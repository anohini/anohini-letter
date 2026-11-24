package com.anohini.letter.kiosk.photos

import kotlinx.coroutines.flow.Flow

/** Photos shown by the idle photo frame, newest first. */
const val MAX_FRAME_PHOTOS = 30

/**
 * A family photo sent on purpose for the home photo frame (`households/{id}/photos`).
 * Not a camera frame: these never enter the captioning pipeline. [note] is the few words
 * the family wrote with it and [from] the name the sender typed (each null when none).
 *
 * Equality is by identity; [jpeg] is treated as read-only.
 */
class HomePhoto(
    val id: String,
    val jpeg: ByteArray,
    val width: Int,
    val height: Int,
    val addedAtMillis: Long,
    val note: String? = null,
    val from: String? = null
)

/** A text field of a photo document as shown: trimmed, or null when missing, blank or not text. */
fun photoText(raw: Any?): String? = (raw as? String)?.trim()?.takeIf { it.isNotEmpty() }

/** Real-time list of the household's photos, newest first, at most [MAX_FRAME_PHOTOS]. */
fun interface PhotoSource {
    fun photos(householdId: String): Flow<List<HomePhoto>>
}
