package com.anohini.letter.kiosk.letter

import com.anohini.letter.kiosk.caption.CaptionEngineConfig
import com.anohini.letter.kiosk.caption.HybridModels
import com.anohini.letter.kiosk.pipeline.TierCooldown
import com.google.firebase.ai.type.PublicPreviewAPI

/** Room for one small JSON object; a longer answer is cut off and fails [sceneFrom]. */
const val SCENE_MAX_OUTPUT_TOKENS = 128

/** The captions' steady temperature: the scene describes, it does not write. */
const val SCENE_TEMPERATURE = 0.2f

/**
 * Writes the scene of Ano's illustration with Firebase AI Logic on the captions' tiered route
 * (on-device PREVIEW, then STABLE, then cloud unless privacy-first), sharing their
 * [cooldown]. Text only: the finished letter goes in, never an image. The cloud gets the
 * letter with every registered name replaced by "someone" ([withoutNames]); if the names
 * cannot be read there is no scene, as the names check needs them.
 *
 * Only a model that fails falls through to the next tier; an answer that is not a valid
 * scene ([sceneFrom]) is no scene, so a weak answer never puts an on-device tier on
 * cooldown or sends the letter to the cloud.
 */
@OptIn(PublicPreviewAPI::class)
class FirebaseSceneAuthor(
    captionConfig: CaptionEngineConfig = CaptionEngineConfig(),
    cooldown: TierCooldown = TierCooldown(),
    private val registeredNames: () -> List<String> = { emptyList() }
) : SceneAuthor {

    private val models = HybridModels(
        captionConfig.copy(maxOutputTokens = SCENE_MAX_OUTPUT_TOKENS, temperature = SCENE_TEMPERATURE),
        cooldown
    )

    override suspend fun describe(letterText: String): LetterScene? {
        val names = runCatching { registeredNames() }.getOrNull() ?: return null
        val onDevicePrompt = scenePrompt(letterText)
        val cloudPrompt = scenePrompt(withoutNames(letterText, names))
        val answer = models.generate { model, onDevice ->
            model.generateContent(if (onDevice) onDevicePrompt else cloudPrompt).text
        }
        return sceneFrom(answer, letterText, names)
    }
}
