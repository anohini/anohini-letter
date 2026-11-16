package com.anohini.letter.family.timeline

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.family.household.CaptionFields
import com.anohini.letter.family.household.toMillis
import com.google.firebase.Timestamp
import java.util.Date

/**
 * Converts one caption document into an entry, or null when it cannot be shown
 * (missing or blank text, missing or wrongly typed capturedAt).
 */
fun captionEntryOrNull(id: String, data: Map<String, Any?>): CaptionEntry? {
    val text = (data[CaptionFields.TEXT] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val capturedAtMillis = millisOrNull(data[CaptionFields.CAPTURED_AT]) ?: return null
    return CaptionEntry(
        id = id,
        capturedAtMillis = capturedAtMillis,
        text = text,
        source = captionSourceOf(data[CaptionFields.SOURCE])
    )
}

/**
 * Only an explicit "ON_DEVICE" is disclosed as on-device. Anything else, including
 * a missing or unknown value, is disclosed as cloud.
 */
fun captionSourceOf(value: Any?): CaptionSource =
    if (value == CaptionSource.ON_DEVICE.name) CaptionSource.ON_DEVICE else CaptionSource.IN_CLOUD

fun CaptionSource.toProcessingSource(): ProcessingSource = when (this) {
    CaptionSource.ON_DEVICE -> ProcessingSource.ON_DEVICE
    CaptionSource.IN_CLOUD -> ProcessingSource.IN_CLOUD
}

private fun millisOrNull(value: Any?): Long? = when (value) {
    is Timestamp -> value.toMillis()
    is Date -> value.time
    else -> null
}
