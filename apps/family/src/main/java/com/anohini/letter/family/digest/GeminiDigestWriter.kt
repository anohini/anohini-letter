package com.anohini.letter.family.digest

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import java.io.IOException

const val DIGEST_MODEL = "gemini-2.5-flash"

private const val TAG = "GeminiDigestWriter"

data class DigestModelConfig(
    val modelName: String = DIGEST_MODEL,
    val maxOutputTokens: Int = 400,
    val temperature: Float = 0.4f
)

/**
 * Writes the weekly digest with Gemini through Firebase AI Logic, cloud only:
 * a week of caption text is long context, the cloud half of the hybrid design.
 * Only caption text is sent; no image ever exists on the family side of this call.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiDigestWriter(
    private val config: DigestModelConfig = DigestModelConfig()
) : DigestWriter {

    private val model: GenerativeModel by lazy { buildModel(config) }

    override suspend fun write(prompt: String): String? =
        try {
            model.generateContent(prompt).text
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Digest generation failed", e)
            throw RemoteFailure(kindOf(e), e)
        }

    private fun kindOf(e: Exception): RemoteErrorKind =
        if (e is RequestTimeoutException || e is IOException || e.cause is IOException) {
            RemoteErrorKind.NETWORK
        } else {
            RemoteErrorKind.OTHER
        }

    private fun buildModel(config: DigestModelConfig): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = config.modelName,
            // Thinking is off: a short summary does not need it, and it keeps latency low.
            generationConfig = generationConfig {
                temperature = config.temperature
                maxOutputTokens = config.maxOutputTokens
                thinkingConfig = thinkingConfig { thinkingBudget = 0 }
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD)
        )
}
