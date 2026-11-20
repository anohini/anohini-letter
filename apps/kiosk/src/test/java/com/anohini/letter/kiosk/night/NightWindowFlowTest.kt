package com.anohini.letter.kiosk.night

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class NightWindowFlowTest {

    @Test
    fun `emits the window at start and then only its changes`() = runTest {
        var time = LocalTime.of(18, 59)
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch { nightWindowFlow(now = { time }).collect { seen += it } }
        runCurrent()
        assertEquals(listOf(false), seen)
        advanceTimeBy(NIGHT_WINDOW_POLL_MILLIS)
        runCurrent()
        assertEquals(listOf(false), seen)
        time = LocalTime.of(19, 0)
        advanceTimeBy(NIGHT_WINDOW_POLL_MILLIS)
        runCurrent()
        assertEquals(listOf(false, true), seen)
        time = LocalTime.of(6, 0)
        advanceTimeBy(NIGHT_WINDOW_POLL_MILLIS)
        runCurrent()
        assertEquals(listOf(false, true, false), seen)
    }
}
