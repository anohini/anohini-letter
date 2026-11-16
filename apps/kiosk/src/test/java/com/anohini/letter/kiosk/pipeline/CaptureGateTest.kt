package com.anohini.letter.kiosk.pipeline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureGateTest {

    private var now = 0L
    private val gate = CaptureGate(InferenceThrottle(intervalMillis = 60_000L, clock = { now }))

    @Test
    fun `motion starts a capture when idle`() {
        assertTrue(gate.tryBeginOnMotion())
        assertTrue(gate.isInFlight)
    }

    @Test
    fun `nothing starts while a capture is in flight`() {
        assertTrue(gate.tryBeginOnMotion())
        now = 120_000L
        gate.requestForced()
        assertFalse(gate.tryBeginOnMotion())
        assertFalse(gate.tryBeginForced())
    }

    @Test
    fun `a failed capture never causes an immediate retry`() {
        assertTrue(gate.tryBeginOnMotion())
        gate.finish() // e.g. BUSY or BACKGROUND_USE_BLOCKED
        now = 1_000L
        assertFalse(gate.tryBeginOnMotion())
        assertFalse(gate.isInFlight)
    }

    @Test
    fun `motion is allowed again after the interval`() {
        assertTrue(gate.tryBeginOnMotion())
        gate.finish()
        now = 60_000L
        assertTrue(gate.tryBeginOnMotion())
    }

    @Test
    fun `forced capture runs only when requested`() {
        assertFalse(gate.tryBeginForced())
        gate.requestForced()
        assertTrue(gate.tryBeginForced())
    }

    @Test
    fun `forced request is consumed once`() {
        gate.requestForced()
        assertTrue(gate.tryBeginForced())
        gate.finish()
        assertFalse(gate.tryBeginForced())
    }

    @Test
    fun `forced capture bypasses and does not consume the throttle`() {
        assertTrue(gate.tryBeginOnMotion())
        gate.finish()
        now = 1_000L
        gate.requestForced()
        assertTrue(gate.tryBeginForced())
        gate.finish()
        now = 60_000L
        assertTrue(gate.tryBeginOnMotion())
    }

    @Test
    fun `forced request waits while in flight`() {
        assertTrue(gate.tryBeginOnMotion())
        gate.requestForced()
        assertFalse(gate.tryBeginForced())
        gate.finish()
        assertTrue(gate.tryBeginForced())
    }
}
