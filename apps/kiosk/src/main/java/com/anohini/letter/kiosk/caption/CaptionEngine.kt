package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource

/** A cleaned, single-sentence caption and the route that produced it. */
data class CaptionResult(
    val text: String,
    val source: CaptionSource
)

/**
 * Turns one camera frame into one sentence.
 *
 * The caller owns [image] and is responsible for recycling it; implementations
 * must not keep a reference to it (or to any copy) after returning.
 */
interface CaptionEngine {
    suspend fun caption(image: Bitmap): CaptionResult
}

/** Thrown when the model returned nothing usable as a caption. */
class EmptyCaptionException : IllegalStateException("The model returned an empty caption.")

fun CaptionResult.toEntry(id: String, capturedAtMillis: Long): CaptionEntry =
    CaptionEntry(
        id = id,
        capturedAtMillis = capturedAtMillis,
        text = text,
        source = source
    )
