package com.anohini.letter.kiosk.caption

import com.anohini.letter.kiosk.pipeline.TextModel
import com.anohini.letter.kiosk.pipeline.TierCooldown

/** The change check answers one word; a few tokens leave room for punctuation. */
const val CHANGE_CHECK_MAX_OUTPUT_TOKENS = 8

/** Near-deterministic answers for a yes/no style question. */
const val CHANGE_CHECK_TEMPERATURE = 0f

/**
 * Text-only prompts on the same tiered route as captioning (on-device PREVIEW, then
 * STABLE, then cloud unless privacy-first), with a small output budget and low
 * temperature. Pass the same [cooldown] as the caption engine so an AICore failure
 * seen by either is skipped by both. Only caption text is sent here, never an image.
 */
class FirebaseTextModel(
    captionConfig: CaptionEngineConfig = CaptionEngineConfig(),
    cooldown: TierCooldown = TierCooldown()
) : TextModel {

    private val config = captionConfig.copy(
        maxOutputTokens = CHANGE_CHECK_MAX_OUTPUT_TOKENS,
        temperature = CHANGE_CHECK_TEMPERATURE
    )

    private val models = HybridModels(config, cooldown)

    override suspend fun generate(prompt: String): String? =
        models.generate { model, _ -> model.generateContent(prompt).text }
}
