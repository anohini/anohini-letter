package com.anohini.letter.kiosk.pictures

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.imageConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** The image model the family app draws with too: Gemini 2.5 Flash Image, image in and image out. */
const val PORTRAIT_MODEL = "gemini-2.5-flash-image"

private const val TAG = "GeminiPortraitPainter"
private const val JPEG_MIME = "image/jpeg"

/**
 * Draws a person's portrait with Gemini through Firebase AI Logic, cloud only (on-device
 * models produce text only), square (1:1), as the family app's `GeminiPicturePainter`
 * draws it: the reference images in their order (the face photo, then the style
 * reference), then the prompt, in one call (no retry), the first drawn image out, fitted as a
 * JPEG for Firestore. A refusal (blocked prompt or image) is "no image", not an error; any
 * other failure is a [PictureFailure].
 */
@OptIn(PublicPreviewAPI::class)
class GeminiPortraitPainter(
    override val modelName: String = PORTRAIT_MODEL
) : PortraitPainter {

    private val model: GenerativeModel by lazy { buildModel() }

    override suspend fun paint(prompt: String, references: List<ByteArray>): ByteArray? =
        try {
            // The images first, in order, then the words, as Gemini recommends for image-and-text prompts.
            val response = model.generateContent(
                content {
                    references.forEach { jpeg -> inlineData(jpeg, JPEG_MIME) }
                    text(prompt)
                }
            )
            val bitmap = drawnImage(response)
            if (bitmap == null) {
                Log.w(TAG, "No image in the reply (finish: ${response.candidates.firstOrNull()?.finishReason?.name})")
                null
            } else {
                withContext(Dispatchers.Default) {
                    try {
                        fitDrawing(bitmap, PORTRAIT_EDGE_PX)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PromptBlockedException) {
            Log.w(TAG, "Portrait prompt was blocked", e)
            null
        } catch (e: ResponseStoppedException) {
            Log.w(TAG, "Portrait reply was stopped", e)
            null
        } catch (e: ContentBlockedException) {
            Log.w(TAG, "Portrait content was blocked", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Portrait generation failed", e)
            throw PictureFailure(kindOf(e), e)
        }

    /** The first drawn (not thought) image of the first candidate. */
    private fun drawnImage(response: GenerateContentResponse) =
        response.candidates.firstOrNull()?.content?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull { !it.isThought }
            ?.image

    private fun kindOf(e: Exception): PictureErrorKind =
        if (e is RequestTimeoutException || e is IOException || e.cause is IOException) {
            PictureErrorKind.NETWORK
        } else {
            PictureErrorKind.OTHER
        }

    private fun buildModel(): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            // Gemini image models answer with an image and, sometimes, a few words.
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
                imageConfig = imageConfig { aspectRatio = AspectRatio.SQUARE_1x1 }
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD)
        )
}
