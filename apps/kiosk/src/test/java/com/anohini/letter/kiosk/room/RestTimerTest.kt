package com.anohini.letter.kiosk.room

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class RestTimerTest {

    private val director = AnoDirector()

    @Test
    fun `rest intervals stay within the configured range`() {
        val random = Random(7)
        repeat(1_000) {
            val interval = restIntervalMillis(random)
            assertTrue(interval in REST_MIN_MILLIS..REST_MAX_MILLIS)
        }
    }

    @Test
    fun `the hold plays once the rest interval has passed`() = runTest {
        backgroundScope.launch { director.runRestTimer { 60_000L } }
        advanceTimeBy(59_999L)
        runCurrent()
        assertTrue(director.state.value.resting)
        advanceTimeBy(1L)
        runCurrent()
        assertFalse(director.state.value.resting)
        assertEquals("ano_idle", director.state.value.playing.name)
    }

    @Test
    fun `the timer starts over after every rest`() = runTest {
        backgroundScope.launch { director.runRestTimer { 60_000L } }
        advanceTimeBy(60_001L)
        director.clipEnded() // the idle hold ends; she rests again
        runCurrent()
        advanceTimeBy(59_000L)
        runCurrent()
        assertTrue(director.state.value.resting)
        advanceTimeBy(1_001L)
        runCurrent()
        assertFalse(director.state.value.resting)
    }

    @Test
    fun `a request during the rest cancels the pending hold`() = runTest {
        backgroundScope.launch { director.runRestTimer { 60_000L } }
        advanceTimeBy(30_000L)
        director.request(AnoPose.TEA)
        runCurrent()
        advanceTimeBy(40_000L)
        runCurrent()
        assertEquals("ano_d_to_r10", director.state.value.playing.name)
    }
}
