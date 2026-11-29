package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap
import android.util.Log
import com.anohini.letter.kiosk.BuildConfig
import com.anohini.letter.kiosk.pipeline.TierCooldown
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "FirebaseCaptionEngine"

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
 *
 * With registered faces from [referenceFaces], each on-device tier makes two calls on the
 * same model: a match call (the collage of frame plus labelled reference faces, see
 * [buildFaceCollage], with [faceMatchPrompt], parsed by [parseMatchedNames]), then the
 * caption call on the plain frame with [captionPromptWithNames]. A failed match call only
 * drops the names. The cloud tier always gets the plain frame and [CAPTION_PROMPT]
 * ([captionPromptForTier]): family faces and names never leave the kiosk. A null source
 * (feature off) or an empty registry captions exactly as without faces.
 *
 * A caption with an off-limits word ([isOffLimitsCaption]) is dropped with
 * [DroppedCaptionException] after the tier that wrote it: the tier still succeeded, so no
 * other tier (and never the cloud) is asked about the same frame.
 */
@OptIn(PublicPreviewAPI::class)
class FirebaseCaptionEngine(
    config: CaptionEngineConfig = CaptionEngineConfig(),
    cooldown: TierCooldown = TierCooldown(),
    private val referenceFaces: ReferenceFaceSource? = null
) : CaptionEngine {

    private val models = HybridModels(config, cooldown)

    override suspend fun caption(image: Bitmap): CaptionResult {
        val collage = buildCollageOrNull(image)
        val scaled = downscaleForCaption(image)
        try {
            val plainPrompt = content {
                image(scaled)
                text(CAPTION_PROMPT)
            }
            // An empty answer counts as a tier failure, so the next tier is tried.
            val result = models.generate { model, onDevice ->
                val names = if (onDevice && collage != null) matchNames(model, collage) else emptyList()
                val promptText = captionPromptForTier(onDevice, names)
                val prompt = if (promptText == CAPTION_PROMPT) {
                    plainPrompt
                } else {
                    content {
                        image(scaled)
                        text(promptText)
                    }
                }
                val response = model.generateContent(prompt)
                val text = cleanCaption(response.text) ?: throw EmptyCaptionException()
                CaptionResult(text = text, source = mapInferenceSource(response.inferenceSource))
            }
            return keptOrDropped(result)
        } finally {
            // Image discarded after captioning: the downscaled copy and the collage are
            // freed here, the caller frees the original frame. Nothing is written to disk.
            if (scaled !== image) scaled.recycle()
            collage?.image?.recycle()
        }
    }

    /** [result], or [DroppedCaptionException] when it may not be kept; its words are logged in debug builds only. */
    private fun keptOrDropped(result: CaptionResult): CaptionResult {
        if (!isOffLimitsCaption(result.text)) return result
        if (BuildConfig.DEBUG) Log.d(TAG, "Caption dropped (off-limits word): ${result.text}")
        throw DroppedCaptionException()
    }

    /**
     * On-device match step: which registered people the model sees in the collage. Any
     * failure (other than cancellation) logs a warning and returns no names, so the tier
     * still captions, just without names.
     */
    private suspend fun matchNames(model: GenerativeModel, collage: FaceCollage): List<String> =
        try {
            val response = model.generateContent(
                content {
                    image(collage.image)
                    text(faceMatchPrompt(collage.names))
                }
            )
            parseMatchedNames(response.text, collage.names)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Face match failed; captioning without names", e)
            emptyList()
        }

    /**
     * The on-device collage, or null when there are no registered faces. Reference face
     * bitmaps are recycled as soon as they are drawn. Any failure falls back to the plain
     * frame, so a broken registry never stops captioning.
     */
    private fun buildCollageOrNull(frame: Bitmap): FaceCollage? {
        val source = referenceFaces ?: return null
        val faces = try {
            source.loadReferenceFaces()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Reference faces could not be loaded; captioning without them", e)
            return null
        }
        if (faces.isEmpty()) return null
        return try {
            FaceCollage(buildFaceCollage(frame, faces), faces.map { it.name })
        } catch (e: Exception) {
            Log.w(TAG, "Face collage could not be built; captioning without it", e)
            null
        } finally {
            faces.forEach { it.image.recycle() }
        }
    }

    private class FaceCollage(val image: Bitmap, val names: List<String>)
}
