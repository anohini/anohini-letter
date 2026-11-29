package com.anohini.letter.kiosk.pipeline

/**
 * A text-only prompt in two versions, one per kind of tier: [onDevice] for the kiosk's own
 * models, which may name registered people as the captions do, and [cloud] for the cloud
 * model, with every registered name replaced by "someone" (cloud never gets faces or names).
 * A null [cloud] means the names could not be read, so the cloud is not asked at all.
 */
data class TextPrompt(val onDevice: String, val cloud: String?)

/** Thrown by the cloud tier when there is no [TextPrompt.cloud]; the tier fails and nothing is sent. */
class CloudPromptUnavailableException :
    IllegalStateException("Registered names could not be read; the cloud is not asked.")

/** The version of this prompt for a tier; throws [CloudPromptUnavailableException] for the cloud without one. */
fun TextPrompt.forTier(onDevice: Boolean): String =
    if (onDevice) this.onDevice else cloud ?: throw CloudPromptUnavailableException()
