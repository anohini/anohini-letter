package com.anohini.letter.kiosk.pipeline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureGateTest {

    private var now = 0L
    private val policy = SendPolicy(
        minSendIntervalMillis = 600_000L,
        heartbeatIntervalMillis = 3_600_000L,
        clock = { now }
    )
    private val gate = CaptureGate(InferenceThrottle(intervalMillis = 60_000L, clock = { now }), policy)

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

    // --- send policy on top of the throttle ---

    @Test
    fun `motion is blocked while the last sent caption is younger than the min send interval`() {
        policy.recordSent("A")
        now = 599_999L
        assertFalse(gate.tryBeginOnMotion())
        assertFalse(gate.isInFlight)
    }

    @Test
    fun `a blocked motion does not use up the throttle`() {
        policy.recordSent("A")
        now = 599_999L
        assertFalse(gate.tryBeginOnMotion())
        now = 600_000L
        assertTrue(gate.tryBeginOnMotion())
    }

    @Test
    fun `heartbeat starts only when due`() {
        now = 3_599_999L
        assertFalse(gate.tryBeginHeartbeat())
        now = 3_600_000L
        assertTrue(gate.tryBeginHeartbeat())
        assertTrue(gate.isInFlight)
    }

    @Test
    fun `heartbeat bypasses the min send interval and the throttle`() {
        assertTrue(gate.tryBeginOnMotion()) // uses the throttle
        gate.finish()
        policy.recordSent("A")
        now = 3_600_000L
        assertTrue(gate.tryBeginHeartbeat())
    }

    @Test
    fun `heartbeat waits while a caption is in flight`() {
        now = 3_600_000L
        gate.requestForced()
        assertTrue(gate.tryBeginForced())
        assertFalse(gate.tryBeginHeartbeat())
        gate.finish()
        assertTrue(gate.tryBeginHeartbeat())
    }

    @Test
    fun `a failed heartbeat is not retried until the next heartbeat`() {
        now = 3_600_000L
        assertTrue(gate.tryBeginHeartbeat())
        gate.finish() // nothing was sent
        now = 3_601_000L
        assertFalse(gate.tryBeginHeartbeat())
    }
}
