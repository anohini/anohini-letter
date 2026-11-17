package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap
import android.util.Log
import com.anohini.letter.kiosk.pipeline.TierCooldown
import com.google.firebase.ai.type.Content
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
 * With registered faces from [referenceFaces], the on-device tiers get one collage image
 * (the frame plus labelled reference faces, see [buildFaceCollage]) and
 * [faceCaptionPrompt]. The cloud tier always gets the plain frame and [CAPTION_PROMPT]:
 * family faces and names never leave the kiosk. A null source (feature off) or an empty
 * registry captions exactly as without faces.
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
            val facePrompt: Content? = collage?.let { built ->
                content {
                    image(built.image)
                    text(faceCaptionPrompt(built.names))
                }
            }
            // An empty answer counts as a tier failure, so the next tier is tried.
            return models.generate { model, onDevice ->
                val prompt = if (onDevice && facePrompt != null) facePrompt else plainPrompt
                val response = model.generateContent(prompt)
                val text = cleanCaption(response.text) ?: throw EmptyCaptionException()
                CaptionResult(text = text, source = mapInferenceSource(response.inferenceSource))
            }
        } finally {
            // Image discarded after captioning: the downscaled copy and the collage are
            // freed here, the caller frees the original frame. Nothing is written to disk.
            if (scaled !== image) scaled.recycle()
            collage?.image?.recycle()
        }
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
