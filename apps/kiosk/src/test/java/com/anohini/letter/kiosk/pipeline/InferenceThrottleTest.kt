package com.anohini.letter.kiosk.pipeline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InferenceThrottleTest {

    private var now = 0L
    private val throttle = InferenceThrottle(intervalMillis = 60_000L, clock = { now })

    @Test
    fun `first attempt is allowed`() {
        assertTrue(throttle.tryAcquire())
    }

    @Test
    fun `second attempt within the interval is denied`() {
        assertTrue(throttle.tryAcquire())
        now = 59_999L
        assertFalse(throttle.tryAcquire())
    }

    @Test
    fun `attempt after the interval is allowed`() {
        assertTrue(throttle.tryAcquire())
        now = 60_000L
        assertTrue(throttle.tryAcquire())
    }

    @Test
    fun `denied attempts do not extend the window`() {
        assertTrue(throttle.tryAcquire())
        now = 30_000L
        assertFalse(throttle.tryAcquire())
        now = 60_000L
        assertTrue(throttle.tryAcquire())
    }

    @Test
    fun `the window restarts from the last allowed attempt`() {
        assertTrue(throttle.tryAcquire())
        now = 70_000L
        assertTrue(throttle.tryAcquire())
        now = 100_000L
        assertFalse(throttle.tryAcquire())
    }
}
