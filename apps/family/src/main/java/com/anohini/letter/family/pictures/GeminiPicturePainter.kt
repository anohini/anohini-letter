package com.anohini.letter.family.pictures

import android.util.Log
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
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

/**
 * The one image model for Ano's pictures: Gemini 2.5 Flash Image, image in and image out
 * through Firebase AI Logic (`responseModalities` TEXT + IMAGE, firebase-ai 18.2.0).
 */
const val PICTURE_MODEL = "gemini-2.5-flash-image"

private const val TAG = "GeminiPicturePainter"
private const val JPEG_MIME = "image/jpeg"

/**
 * Draws the portraits and the daily pictures with Gemini through Firebase AI Logic, cloud
 * only (on-device models produce text only): the reference JPEGs in their order (the style
 * reference, then the face photo, for a portrait; the portraits in the scene, or none, for a
 * day) and the template prompt in, the first drawn image out, fitted as a JPEG for
 * Firestore. A refusal (blocked prompt or image) is "no image", not an error.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiPicturePainter(
    override val modelName: String = PICTURE_MODEL
) : PicturePainter {

    private val portraitModel: GenerativeModel by lazy { buildModel(AspectRatio.SQUARE_1x1) }
    private val sceneModel: GenerativeModel by lazy { buildModel(AspectRatio.LANDSCAPE_4x3) }

    override suspend fun paint(request: PaintRequest): ByteArray? =
        try {
            val model = if (request.kind == PictureKind.PORTRAIT) portraitModel else sceneModel
            // The images first, then the words, as Gemini recommends for image-and-text prompts.
            val response = model.generateContent(
                content {
                    request.references.forEach { jpeg -> inlineData(jpeg, JPEG_MIME) }
                    text(request.prompt)
                }
            )
            val bitmap = drawnImage(response)
            if (bitmap == null) {
                Log.w(TAG, "No image in the reply (finish: ${response.candidates.firstOrNull()?.finishReason?.name})")
                null
            } else {
                withContext(Dispatchers.Default) { fitDrawing(bitmap, edgeFor(request.kind)) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PromptBlockedException) {
            Log.w(TAG, "Picture prompt was blocked", e)
            null
        } catch (e: ResponseStoppedException) {
            Log.w(TAG, "Picture reply was stopped", e)
            null
        } catch (e: ContentBlockedException) {
            Log.w(TAG, "Picture content was blocked", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Picture generation failed", e)
            throw RemoteFailure(kindOf(e), e)
        }

    /** The first drawn (not thought) image of the first candidate. */
    private fun drawnImage(response: GenerateContentResponse) =
        response.candidates.firstOrNull()?.content?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull { !it.isThought }
            ?.image

    private fun edgeFor(kind: PictureKind): Int = if (kind == PictureKind.PORTRAIT) PORTRAIT_EDGE_PX else SCENE_EDGE_PX

    private fun kindOf(e: Exception): RemoteErrorKind =
        if (e is RequestTimeoutException || e is IOException || e.cause is IOException) {
            RemoteErrorKind.NETWORK
        } else {
            RemoteErrorKind.OTHER
        }

    private fun buildModel(ratio: AspectRatio): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            // Gemini image models answer with an image and, sometimes, a few words.
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
                imageConfig = imageConfig { aspectRatio = ratio }
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD)
        )
}
