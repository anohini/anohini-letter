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

/** A photo the family app selected on-device and uploaded for the home photo frame. */
data class FramePhoto(
    val id: String,
    /** Remote storage path (Firebase Storage). The family app uploads selections only. */
    val storagePath: String,
    /** Epoch milliseconds when the photo was taken (from media metadata). */
    val takenAtMillis: Long,
    /** On-device selection score components, kept for transparency and tuning. */
    val hasFace: Boolean,
    val smileScore: Float?
)
