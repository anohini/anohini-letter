package com.anohini.letter.kiosk.caption

import com.anohini.letter.core.CaptionSource
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.type.PublicPreviewAPI

/**
 * Maps the Firebase AI Logic processing route to the domain route shown to the family.
 *
 * Anything other than a confirmed on-device result is disclosed as cloud, so an
 * unknown route can never be presented as on-device processing.
 */
@OptIn(PublicPreviewAPI::class)
fun mapInferenceSource(source: InferenceSource?): CaptionSource =
    when (source) {
        InferenceSource.ON_DEVICE -> CaptionSource.ON_DEVICE
        else -> CaptionSource.IN_CLOUD
    }
