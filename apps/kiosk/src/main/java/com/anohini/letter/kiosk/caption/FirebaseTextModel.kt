package com.anohini.letter.kiosk.caption

import com.anohini.letter.kiosk.pipeline.TextModel
import com.google.firebase.ai.GenerativeModel

/** The change check answers one word; a few tokens leave room for punctuation. */
const val CHANGE_CHECK_MAX_OUTPUT_TOKENS = 8

/** Near-deterministic answers for a yes/no style question. */
const val CHANGE_CHECK_TEMPERATURE = 0f

/**
 * Text-only prompts on the same hybrid route as captioning (same inference mode and
 * PREVIEW on-device model), with a small output budget and low temperature.
 * Only caption text is sent here, never an image.
 */
class FirebaseTextModel(captionConfig: CaptionEngineConfig = CaptionEngineConfig()) : TextModel {

    private val config = captionConfig.copy(
        maxOutputTokens = CHANGE_CHECK_MAX_OUTPUT_TOKENS,
        temperature = CHANGE_CHECK_TEMPERATURE
    )

    private val model: GenerativeModel by lazy { buildHybridModel(config) }

    override suspend fun generate(prompt: String): String? = model.generateContent(prompt).text
}
