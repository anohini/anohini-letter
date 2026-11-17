package com.anohini.letter.kiosk.pipeline

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TieredGenerationTest {

    private var now = 0L
    private val cooldown = TierCooldown(cooldownMillis = COOLDOWN, clock = { now })
    private val calls = mutableListOf<String>()
    private val failures = mutableListOf<Pair<String, Throwable>>()
    private val runner = TieredGeneration(cooldown) { name, error -> failures += name to error }

    private fun ok(name: String, onDevice: Boolean = true) =
        GenerationTier(name, onDevice) { calls += name; "$name-result" }

    private fun failing(name: String, error: Throwable = IllegalStateException(name), onDevice: Boolean = true) =
        GenerationTier<String>(name, onDevice) { calls += name; throw error }

    @Test
    fun `first tier success wins and later tiers are not called`() = runTest {
        val result = runner.run(listOf(ok("preview"), ok("stable"), ok("cloud", onDevice = false)))
        assertEquals("preview-result", result)
        assertEquals(listOf("preview"), calls)
    }

    @Test
    fun `failure falls through to the next tier in order`() = runTest {
        val result = runner.run(listOf(failing("preview"), failing("stable"), ok("cloud", onDevice = false)))
        assertEquals("cloud-result", result)
        assertEquals(listOf("preview", "stable", "cloud"), calls)
        assertEquals(listOf("preview", "stable"), failures.map { it.first })
    }

    @Test
    fun `stable is used when only preview fails`() = runTest {
        val result = runner.run(listOf(failing("preview"), ok("stable"), ok("cloud", onDevice = false)))
        assertEquals("stable-result", result)
        assertEquals(listOf("preview", "stable"), calls)
    }

    @Test
    fun `failed on-device tier is skipped during the cooldown`() = runTest {
        runner.run(listOf(failing("preview"), ok("stable")))
        calls.clear()
        now = COOLDOWN - 1
        val result = runner.run(listOf(ok("preview"), ok("stable")))
        assertEquals("stable-result", result)
        assertEquals(listOf("stable"), calls)
    }

    @Test
    fun `failed on-device tier is tried again after the cooldown`() = runTest {
        runner.run(listOf(failing("preview"), ok("stable")))
        calls.clear()
        now = COOLDOWN
        val result = runner.run(listOf(ok("preview"), ok("stable")))
        assertEquals("preview-result", result)
        assertEquals(listOf("preview"), calls)
    }

    @Test
    fun `cloud tier is never skipped`() = runTest {
        val cloudFails = failing("cloud", onDevice = false)
        runCatching { runner.run(listOf(cloudFails)) }
        calls.clear()
        now = 1
        val result = runner.run(listOf(ok("cloud", onDevice = false)))
        assertEquals("cloud-result", result)
        assertEquals(listOf("cloud"), calls)
    }

    @Test
    fun `all on-device tiers cooling down goes straight to cloud`() = runTest {
        runner.run(listOf(failing("preview"), failing("stable"), ok("cloud", onDevice = false)))
        calls.clear()
        now = 1
        val result = runner.run(listOf(ok("preview"), ok("stable"), ok("cloud", onDevice = false)))
        assertEquals("cloud-result", result)
        assertEquals(listOf("cloud"), calls)
    }

    @Test
    fun `privacy-first tries cooling on-device tiers rather than failing with nothing`() = runTest {
        runCatching { runner.run(listOf(failing("preview"), failing("stable"))) }
        calls.clear()
        now = 1
        val result = runner.run(listOf(failing("preview"), ok("stable")))
        assertEquals("stable-result", result)
        assertEquals(listOf("preview", "stable"), calls)
    }

    @Test
    fun `cooldown state is shared between runners using the same cooldown`() = runTest {
        runner.run(listOf(failing("preview"), ok("stable")))
        calls.clear()
        val other = TieredGeneration(cooldown)
        val result = other.run(listOf(ok("preview"), ok("stable")))
        assertEquals("stable-result", result)
        assertEquals(listOf("stable"), calls)
    }

    @Test
    fun `success clears the cooldown of that tier`() = runTest {
        runCatching { runner.run(listOf(failing("preview"))) }
        now = 1
        // Only tier, so it is tried despite cooling down, and succeeds.
        runner.run(listOf(ok("preview")))
        calls.clear()
        val result = runner.run(listOf(ok("preview"), ok("stable")))
        assertEquals("preview-result", result)
        assertEquals(listOf("preview"), calls)
    }

    @Test
    fun `all tiers failing throws the last error`() = runTest {
        val last = IllegalStateException("cloud down")
        try {
            runner.run(listOf(failing("preview"), failing("stable"), failing("cloud", last, onDevice = false)))
            fail("expected an exception")
        } catch (e: IllegalStateException) {
            assertSame(last, e)
        }
    }

    @Test
    fun `cancellation propagates and later tiers are not called`() = runTest {
        val cancel = CancellationException("cancelled")
        try {
            runner.run(listOf(failing("preview", cancel), ok("stable")))
            fail("expected cancellation")
        } catch (e: CancellationException) {
            assertSame(cancel, e)
        }
        assertEquals(listOf("preview"), calls)
        assertTrue(failures.isEmpty())
        assertTrue(!cooldown.isCoolingDown("preview"))
    }

    @Test
    fun `failure excluded by shouldCooldown falls through but is not remembered`() = runTest {
        val skipping = TieredGeneration(cooldown, shouldCooldown = { it.message != "background" })
        val result = skipping.run(
            listOf(failing("preview", IllegalStateException("background")), ok("cloud", onDevice = false))
        )
        assertEquals("cloud-result", result)
        assertEquals(listOf("preview", "cloud"), calls)
        assertTrue(!cooldown.isCoolingDown("preview"))
    }

    @Test
    fun `failure accepted by shouldCooldown is remembered`() = runTest {
        val skipping = TieredGeneration(cooldown, shouldCooldown = { it.message != "background" })
        skipping.run(listOf(failing("preview", IllegalStateException("other")), ok("cloud", onDevice = false)))
        assertTrue(cooldown.isCoolingDown("preview"))
    }

    @Test
    fun `excluded failure is still reported to onTierFailure`() = runTest {
        val reported = mutableListOf<String>()
        val skipping = TieredGeneration(cooldown, shouldCooldown = { false }) { name, _ -> reported += name }
        skipping.run(listOf(failing("preview"), ok("stable")))
        assertEquals(listOf("preview"), reported)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty tier list is rejected`() = runTest {
        runner.run(emptyList<GenerationTier<String>>())
    }

    private companion object {
        const val COOLDOWN = 30 * 60 * 1000L
    }
}
