package com.anohini.letter.core

/**
 * Shared domain models for Anohini Letter.
 * Only text ever travels between the home terminal, the cloud, and the family app.
 * Raw images are captioned and discarded on the device that captured them
 * (or, in cloud mode, immediately after captioning in the cloud).
 */

enum class CaptionSource { ON_DEVICE, IN_CLOUD }

/** One caption: a single sentence about a moment at home, written by AI. */
data class CaptionEntry(
    val id: String,
    /** Epoch milliseconds, device local time at capture. */
    val capturedAtMillis: Long,
    val text: String,
    val source: CaptionSource
)

/** A notice the family should see promptly. MVP scope: late wake-up only. */
data class AnomalyNotice(
    val id: String,
    val detectedAtMillis: Long,
    val kind: Kind,
    val message: String
) {
    enum class Kind { LATE_WAKE_UP, NIGHT_ACTIVITY, NOT_RETURNED }
}

/** The weekly "rhythm of the week" digest, generated in the cloud from captions. */
data class WeeklyDigest(
    val weekStartMillis: Long,
    val summaryText: String,
    val captionCount: Int
)

/**
 * A photo a family member sent for the home photo frame. Stored as a downscaled
 * JPEG Blob in `households/{id}/photos` (Firestore, not Cloud Storage); EXIF is
 * stripped by re-encoding. Each app has its own Firestore mapping of this shape.
 */
data class FramePhoto(
    val id: String,
    val width: Int,
    val height: Int,
    /** Epoch milliseconds when the photo was added. */
    val addedAtMillis: Long,
    /** Firebase Auth uid of the family member who sent it. */
    val addedBy: String,
    /**
     * A few words the family wrote with the photo (1-80 characters), shown on the home
     * terminal while the photo hangs; null when they wrote none.
     */
    val note: String? = null,
    /**
     * The name the sender typed on their phone (1-20 characters), only with a [note];
     * null when they gave none (the terminal then says "From your family").
     */
    val from: String? = null
)
