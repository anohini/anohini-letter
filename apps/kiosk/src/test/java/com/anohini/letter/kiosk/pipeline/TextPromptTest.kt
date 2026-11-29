package com.anohini.letter.kiosk.pipeline

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TextPromptTest {

    @Test
    fun `an on-device tier gets the on-device prompt`() {
        assertEquals("Teruko is here.", TextPrompt(onDevice = "Teruko is here.", cloud = "Someone is here.").forTier(onDevice = true))
    }

    @Test
    fun `the cloud tier gets the cloud prompt`() {
        assertEquals("Someone is here.", TextPrompt(onDevice = "Teruko is here.", cloud = "Someone is here.").forTier(onDevice = false))
    }

    @Test
    fun `without a cloud prompt the on-device tiers still work`() {
        assertEquals("Teruko is here.", TextPrompt(onDevice = "Teruko is here.", cloud = null).forTier(onDevice = true))
    }

    @Test(expected = CloudPromptUnavailableException::class)
    fun `without a cloud prompt the cloud tier is not asked`() {
        TextPrompt(onDevice = "Teruko is here.", cloud = null).forTier(onDevice = false)
    }

    @Test
    fun `a missing cloud prompt is a tier failure, so the tiers fall through and end in an error`() = runTest {
        val prompt = TextPrompt(onDevice = "Teruko is here.", cloud = null)
        val error = runCatching {
            TieredGeneration(TierCooldown()).run(
                listOf(
                    GenerationTier("on-device", onDevice = true) { error("AICore busy: ${prompt.forTier(true)}") },
                    GenerationTier("cloud", onDevice = false) { prompt.forTier(false) }
                )
            )
        }.exceptionOrNull()
        assertEquals(CloudPromptUnavailableException::class, error?.let { it::class })
    }
}
