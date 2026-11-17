package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap
import com.anohini.letter.kiosk.pipeline.TierCooldown
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content

/**
 * Cloud model name. Used by the cloud tier, the last resort after both on-device
 * models (never under privacy-first mode). See [HybridModels].
 */
const val CLOUD_CAPTION_MODEL = "gemini-2.5-flash"

data class CaptionEngineConfig(
    /** Privacy-first mode: on-device tiers only, the image never leaves the device. */
    val privacyFirst: Boolean = false,
    val cloudModelName: String = CLOUD_CAPTION_MODEL,
    val maxOutputTokens: Int = 64,
    val temperature: Float = 0.2f
)

/**
 * Hybrid captioning via Firebase AI Logic: on-device PREVIEW, then on-device STABLE,
 * then cloud unless privacy-first. Pass the same [cooldown] as the change check.
 */
@OptIn(PublicPreviewAPI::class)
class FirebaseCaptionEngine(
    config: CaptionEngineConfig = CaptionEngineConfig(),
    cooldown: TierCooldown = TierCooldown()
) : CaptionEngine {

    private val models = HybridModels(config, cooldown)

    override suspend fun caption(image: Bitmap): CaptionResult {
        val scaled = downscaleForCaption(image)
        try {
            val prompt = content {
                image(scaled)
                text(CAPTION_PROMPT)
            }
            // An empty answer counts as a tier failure, so the next tier is tried.
            return models.generate { model ->
                val response = model.generateContent(prompt)
                val text = cleanCaption(response.text) ?: throw EmptyCaptionException()
                CaptionResult(text = text, source = mapInferenceSource(response.inferenceSource))
            }
        } finally {
            // Image discarded after captioning: the downscaled copy is freed here,
            // the caller frees the original frame. Nothing is written to disk.
            if (scaled !== image) scaled.recycle()
        }
    }
}
