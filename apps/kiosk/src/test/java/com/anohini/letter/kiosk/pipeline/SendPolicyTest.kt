package com.anohini.letter.kiosk.pipeline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SendPolicyTest {

    private var now = 1_000L
    private val policy = SendPolicy(
        minSendIntervalMillis = 600_000L,
        heartbeatIntervalMillis = 3_600_000L,
        clock = { now }
    )

    @Test
    fun `motion capture is allowed before anything was sent`() {
        assertTrue(policy.allowsMotionCapture())
        assertNull(policy.lastSentText())
    }

    @Test
    fun `motion capture is blocked while the last sent caption is young`() {
        policy.recordSent("Someone seems to be reading.")
        now += 599_999L
        assertFalse(policy.allowsMotionCapture())
    }

    @Test
    fun `motion capture is allowed again after the min send interval`() {
        policy.recordSent("Someone seems to be reading.")
        now += 600_000L
        assertTrue(policy.allowsMotionCapture())
    }

    @Test
    fun `the last sent text is remembered`() {
        policy.recordSent("A")
        policy.recordSent("B")
        assertEquals("B", policy.lastSentText())
    }

    @Test
    fun `heartbeat is not due right after start`() {
        now += 3_599_999L
        assertFalse(policy.isHeartbeatDue())
    }

    @Test
    fun `heartbeat is due when nothing was sent since start for an hour`() {
        now += 3_600_000L
        assertTrue(policy.isHeartbeatDue())
    }

    @Test
    fun `a send moves the heartbeat window`() {
        now += 3_000_000L
        policy.recordSent("A")
        now += 3_599_999L
        assertFalse(policy.isHeartbeatDue())
        now += 1L
        assertTrue(policy.isHeartbeatDue())
    }

    @Test
    fun `a heartbeat attempt moves the window even if nothing gets sent`() {
        now += 3_600_000L
        policy.recordHeartbeatAttempt()
        assertFalse(policy.isHeartbeatDue())
        now += 3_600_000L
        assertTrue(policy.isHeartbeatDue())
    }

    @Test
    fun `a heartbeat attempt does not unblock motion gating`() {
        policy.recordSent("A")
        now += 1_000L
        policy.recordHeartbeatAttempt()
        assertFalse(policy.allowsMotionCapture())
    }
}
