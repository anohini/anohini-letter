package com.anohini.letter.kiosk.letter

import com.anohini.letter.kiosk.caption.CaptionEngineConfig
import com.anohini.letter.kiosk.caption.HybridModels
import com.anohini.letter.kiosk.caption.mapInferenceSource
import com.anohini.letter.kiosk.pipeline.TierCooldown
import com.google.firebase.ai.type.PublicPreviewAPI
import java.time.ZoneId

/** Room for five short sentences; [cleanLetter] trims anything longer. */
const val LETTER_MAX_OUTPUT_TOKENS = 256

/** A little warmer than captions (0.2), still steady. */
const val LETTER_TEMPERATURE = 0.4f

/** Thrown when a model returned nothing usable as a letter, so the next tier is tried. */
class EmptyLetterException : IllegalStateException("The model returned no usable letter.")

/**
 * Writes the daily letter with Firebase AI Logic on the same tiered route as captions:
 * on-device PREVIEW, then STABLE, then cloud unless privacy-first, sharing the captions'
 * [cooldown]. Text only: the day's notes go in, never an image. On the device the prompt
 * names people as the notes do; the cloud gets the notes with every registered name
 * replaced by "someone" ([withoutNames]), as captions never give the cloud names. If the
 * names cannot be read, the cloud is not asked.
 */
@OptIn(PublicPreviewAPI::class)
class FirebaseLetterAuthor(
    captionConfig: CaptionEngineConfig = CaptionEngineConfig(),
    cooldown: TierCooldown = TierCooldown(),
    private val registeredNames: () -> List<String> = { emptyList() },
    private val zone: () -> ZoneId = ZoneId::systemDefault
) : LetterAuthor {

    private val models = HybridModels(
        captionConfig.copy(maxOutputTokens = LETTER_MAX_OUTPUT_TOKENS, temperature = LETTER_TEMPERATURE),
        cooldown
    )

    override suspend fun write(notes: List<DayNote>): LetterDraft {
        val onDevicePrompt = letterPrompt(noteLines(notes, zone()), LetterPeople.AS_IN_NOTES)
        val cloudPrompt = runCatching { registeredNames() }.getOrNull()?.let { names ->
            letterPrompt(noteLines(notes.map { it.copy(text = withoutNames(it.text, names)) }, zone()), LetterPeople.ANONYMOUS)
        }
        // An empty answer counts as a tier failure, so the next tier is tried.
        return models.generate { model, onDevice ->
            val prompt = if (onDevice) onDevicePrompt else cloudPrompt ?: throw NamesUnavailableException()
            val response = model.generateContent(prompt)
            val text = cleanLetter(response.text) ?: throw EmptyLetterException()
            LetterDraft(text = text, source = mapInferenceSource(response.inferenceSource))
        }
    }

    private class NamesUnavailableException :
        IllegalStateException("Registered names could not be read; the cloud is not asked for the letter.")
}
