package com.anohini.letter.kiosk.caption

import android.util.Log
import com.anohini.letter.kiosk.pipeline.GenerationTier
import com.anohini.letter.kiosk.pipeline.TierCooldown
import com.anohini.letter.kiosk.pipeline.TieredGeneration
import com.anohini.letter.kiosk.pipeline.isNotInForegroundFailure
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig

private const val TAG = "HybridModel"

/** Tier names; also the cooldown keys shared by captioning and the change check. */
internal const val TIER_ON_DEVICE_PREVIEW = "on-device-preview"
internal const val TIER_ON_DEVICE_STABLE = "on-device-stable"
internal const val TIER_CLOUD = "cloud"

/**
 * Hybrid generation via Firebase AI Logic as an explicit, ordered list of models:
 *
 * 1. on-device PREVIEW model (`ONLY_ON_DEVICE`)
 * 2. on-device STABLE model (`ONLY_ON_DEVICE`)
 * 3. cloud model (`ONLY_IN_CLOUD`) - omitted under [CaptionEngineConfig.privacyFirst]
 *
 * The first success wins. A failing on-device model is skipped for a cooldown
 * (see [TierCooldown]), shared by captioning and the change check so both always
 * follow the same processing route. Each model is built lazily, on first use.
 * Every tier failure is logged with its tier name so logcat shows why it fell through.
 * A failure caused by the app not being in the foreground is not put on cooldown.
 */
@OptIn(PublicPreviewAPI::class)
internal class HybridModels(
    private val config: CaptionEngineConfig,
    cooldown: TierCooldown
) {
    private val runner = TieredGeneration(
        cooldown,
        shouldCooldown = { !isNotInForegroundFailure(it) }
    ) { tierName, error ->
        Log.w(TAG, "Tier $tierName failed; falling through", error)
    }

    private val preview: GenerativeModel by lazy { buildOnDeviceModel(config, OnDeviceModelOption.PREVIEW) }
    private val stable: GenerativeModel by lazy { buildOnDeviceModel(config, OnDeviceModelOption.STABLE) }
    private val cloud: GenerativeModel by lazy { buildCloudModel(config) }

    /**
     * Runs [block] on each tier in order until one succeeds. `onDevice` tells the block
     * whether the model runs on the kiosk, so it can pick on-device-only input (the face
     * collage) and never send it to the cloud.
     */
    suspend fun <T> generate(block: suspend (model: GenerativeModel, onDevice: Boolean) -> T): T {
        val onDevice = listOf(
            GenerationTier(TIER_ON_DEVICE_PREVIEW, onDevice = true) { block(preview, true) },
            GenerationTier(TIER_ON_DEVICE_STABLE, onDevice = true) { block(stable, true) }
        )
        val tiers = if (config.privacyFirst) {
            onDevice
        } else {
            onDevice + GenerationTier(TIER_CLOUD, onDevice = false) { block(cloud, false) }
        }
        return runner.run(tiers)
    }
}

/** Cloud generation config. Thinking is off so the small token budget is spent on the answer. */
private fun cloudGenerationConfig(config: CaptionEngineConfig) = generationConfig {
    temperature = config.temperature
    maxOutputTokens = config.maxOutputTokens
    thinkingConfig = thinkingConfig { thinkingBudget = 0 }
}

@OptIn(PublicPreviewAPI::class)
private fun buildOnDeviceModel(config: CaptionEngineConfig, option: OnDeviceModelOption): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        // Required by the SDK; never used under ONLY_ON_DEVICE.
        modelName = config.cloudModelName,
        generationConfig = cloudGenerationConfig(config),
        onDeviceConfig = OnDeviceConfig(
            mode = InferenceMode.ONLY_ON_DEVICE,
            maxOutputTokens = config.maxOutputTokens,
            temperature = config.temperature,
            modelOption = option
        )
    )

@OptIn(PublicPreviewAPI::class)
private fun buildCloudModel(config: CaptionEngineConfig): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = config.cloudModelName,
        generationConfig = cloudGenerationConfig(config),
        onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD)
    )
