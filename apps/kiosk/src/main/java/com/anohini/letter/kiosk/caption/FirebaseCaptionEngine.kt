package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig

/**
 * Cloud model name. Required to build the hybrid model; used only when
 * PREFER_ON_DEVICE falls back to the cloud (never under privacy-first mode).
 */
const val CLOUD_CAPTION_MODEL = "gemini-2.5-flash"

data class CaptionEngineConfig(
    /** Privacy-first mode: ONLY_ON_DEVICE, the image never leaves the device. */
    val privacyFirst: Boolean = false,
    val cloudModelName: String = CLOUD_CAPTION_MODEL,
    val maxOutputTokens: Int = 64,
    val temperature: Float = 0.2f
) {
    @OptIn(PublicPreviewAPI::class)
    val inferenceMode: InferenceMode
        get() = if (privacyFirst) InferenceMode.ONLY_ON_DEVICE else InferenceMode.PREFER_ON_DEVICE
}

/** Hybrid captioning via Firebase AI Logic: on-device first, cloud fallback unless privacy-first. */
@OptIn(PublicPreviewAPI::class)
class FirebaseCaptionEngine(
    private val config: CaptionEngineConfig = CaptionEngineConfig()
) : CaptionEngine {

    private val model: GenerativeModel by lazy { buildModel(config) }

    override suspend fun caption(image: Bitmap): CaptionResult {
        val scaled = downscaleForCaption(image)
        try {
            val response = model.generateContent(
                content {
                    image(scaled)
                    text(CAPTION_PROMPT)
                }
            )
            val text = cleanCaption(response.text) ?: throw EmptyCaptionException()
            return CaptionResult(text = text, source = mapInferenceSource(response.inferenceSource))
        } finally {
            // Image discarded after captioning: the downscaled copy is freed here,
            // the caller frees the original frame. Nothing is written to disk.
            if (scaled !== image) scaled.recycle()
        }
    }

    private fun buildModel(config: CaptionEngineConfig): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = config.cloudModelName,
            // Cloud side (fallback only). Thinking is off so the small token budget
            // is spent on the sentence itself.
            generationConfig = generationConfig {
                temperature = config.temperature
                maxOutputTokens = config.maxOutputTokens
                thinkingConfig = thinkingConfig { thinkingBudget = 0 }
            },
            onDeviceConfig = OnDeviceConfig(
                mode = config.inferenceMode,
                maxOutputTokens = config.maxOutputTokens,
                temperature = config.temperature,
                modelOption = OnDeviceModelOption.PREVIEW
            )
        )
}
