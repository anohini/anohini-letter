package com.anohini.letter.kiosk.pipeline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TierCooldownTest {

    private var now = 0L
    private val cooldown = TierCooldown(cooldownMillis = 1_000L, clock = { now })

    @Test
    fun `failed tier cools down until it expires`() {
        cooldown.markFailed("preview")
        now = 999L
        assertTrue(cooldown.isCoolingDown("preview"))
        now = 1_000L
        assertFalse(cooldown.isCoolingDown("preview"))
    }

    @Test
    fun `clear forgets every failed tier`() {
        cooldown.markFailed("preview")
        cooldown.markFailed("stable")
        cooldown.clear()
        assertFalse(cooldown.isCoolingDown("preview"))
        assertFalse(cooldown.isCoolingDown("stable"))
    }

    @Test
    fun `failures after clear are remembered again`() {
        cooldown.markFailed("preview")
        cooldown.clear()
        cooldown.markFailed("preview")
        assertTrue(cooldown.isCoolingDown("preview"))
    }

    @Test
    fun `clear on an empty cooldown is harmless`() {
        cooldown.clear()
        assertFalse(cooldown.isCoolingDown("preview"))
    }
}
