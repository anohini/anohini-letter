package com.anohini.letter.kiosk.motion

import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameRequestsTest {

    private val requests = FrameRequests<String>()

    @Test
    fun `no pending request by default`() {
        assertFalse(requests.hasPending)
        assertNull(requests.takePending())
    }

    @Test
    fun `pending request is taken exactly once`() {
        val consumer: (String) -> Unit = {}
        requests.request(consumer)
        assertTrue(requests.hasPending)
        assertSame(consumer, requests.takePending())
        assertNull(requests.takePending())
    }

    @Test
    fun `cancel removes only the matching request`() {
        val first: (String) -> Unit = {}
        val second: (String) -> Unit = {}
        requests.request(first)
        requests.cancel(second)
        assertTrue(requests.hasPending)
        requests.cancel(first)
        assertFalse(requests.hasPending)
    }

    @Test
    fun `awaitNext returns the delivered frame`() = runTest {
        val released = mutableListOf<String>()
        val frame = async { requests.awaitNext(1_000L) { released += it } }
        runCurrent()
        requests.takePending()!!("frame-1")
        assertEquals("frame-1", frame.await())
        assertTrue(released.isEmpty())
    }

    @Test
    fun `awaitNext times out and releases a frame that arrives late`() = runTest {
        val released = mutableListOf<String>()
        val frame = async { requests.awaitNext(1_000L) { released += it } }
        runCurrent()
        val consumer = requests.takePending()!!
        advanceTimeBy(1_001L)
        assertNull(frame.await())
        consumer("late")
        assertEquals(listOf("late"), released)
        assertFalse(requests.hasPending)
    }

    @Test
    fun `awaitNext clears its request when it times out`() = runTest {
        val frame = async { requests.awaitNext(1_000L) { } }
        runCurrent()
        advanceTimeBy(1_001L)
        assertNull(frame.await())
        assertFalse(requests.hasPending)
    }
}
