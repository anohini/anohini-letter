package com.anohini.letter.kiosk.caption

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig

/**
 * Hybrid model via Firebase AI Logic: on-device (PREVIEW model) first, cloud fallback
 * unless [CaptionEngineConfig.privacyFirst]. Shared by captioning and the change check,
 * so both always follow the same processing route.
 */
@OptIn(PublicPreviewAPI::class)
internal fun buildHybridModel(config: CaptionEngineConfig): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = config.cloudModelName,
        // Cloud side (fallback only). Thinking is off so the small token budget
        // is spent on the answer itself.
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
