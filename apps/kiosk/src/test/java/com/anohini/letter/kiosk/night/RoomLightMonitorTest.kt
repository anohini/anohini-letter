package com.anohini.letter.kiosk.night

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STEP = 250L

class RoomLightMonitorTest {

    private var now = 0L
    private val logs = mutableListOf<String>()
    private val monitor = RoomLightMonitor(clock = { now }, log = { logs += it })

    /** Feeds [luma] every [STEP] from [fromMillis] to [toMillis] (both included). */
    private fun feed(luma: Float, fromMillis: Long, toMillis: Long) {
        (fromMillis..toMillis step STEP).forEach { at ->
            now = at
            monitor.onLuma(luma)
        }
    }

    @Test
    fun `unknown until the warm-up has decided, then dark in a dark room`() {
        assertNull(monitor.isDark.value)
        feed(5f, 0L, LIGHT_WARMUP_MILLIS - STEP)
        assertNull(monitor.isDark.value)
        feed(5f, LIGHT_WARMUP_MILLIS, LIGHT_WARMUP_MILLIS)
        assertEquals(true, monitor.isDark.value)
    }

    @Test
    fun `bright at the start, dark after the dark hold, bright again after the bright hold`() {
        feed(90f, 0L, LIGHT_WARMUP_MILLIS)
        assertEquals(false, monitor.isDark.value)
        val darkFrom = LIGHT_WARMUP_MILLIS + STEP
        feed(5f, darkFrom, darkFrom + DARK_HOLD_MILLIS)
        assertEquals(true, monitor.isDark.value)
        val brightFrom = darkFrom + DARK_HOLD_MILLIS + STEP
        feed(90f, brightFrom, brightFrom + BRIGHT_HOLD_MILLIS)
        assertEquals(false, monitor.isDark.value)
    }

    @Test
    fun `each change of the light is logged`() {
        feed(90f, 0L, LIGHT_WARMUP_MILLIS)
        feed(5f, LIGHT_WARMUP_MILLIS + STEP, LIGHT_WARMUP_MILLIS + STEP + DARK_HOLD_MILLIS)
        val changes = logs.filter { it.startsWith("now ") }
        assertEquals(listOf("now bright (mean luma 90.0)", "now dark (mean luma 5.0)"), changes)
    }

    @Test
    fun `the luma and the state are logged once every 30 seconds`() {
        feed(37.24f, 0L, 2 * LIGHT_LOG_INTERVAL_MILLIS)
        val periodic = logs.filter { it.startsWith("mean luma") }
        assertEquals(3, periodic.size)
        assertEquals("mean luma 37.2, unknown", periodic[0])
        assertEquals("mean luma 37.2, bright", periodic[1])
    }

    @Test
    fun `the reading shows the rounded luma, refreshed at most once a second`() {
        assertEquals(RoomLightReading(), monitor.reading.value)
        feed(37.4f, 0L, 0L)
        assertEquals(RoomLightReading(meanLuma = 37, light = null), monitor.reading.value)
        feed(50f, STEP, LIGHT_READING_REFRESH_MILLIS - STEP)
        assertEquals(37, monitor.reading.value.meanLuma)
        feed(50f, LIGHT_READING_REFRESH_MILLIS, LIGHT_READING_REFRESH_MILLIS)
        assertEquals(50, monitor.reading.value.meanLuma)
    }

    @Test
    fun `a change of the light refreshes the reading at once`() {
        val quick = RoomLightMonitor(RoomLightConfig(warmupMillis = 2 * STEP), clock = { now }, log = {})
        listOf(0L, STEP).forEach { at ->
            now = at
            quick.onLuma(8.4f)
        }
        assertEquals(RoomLightReading(meanLuma = 8, light = null), quick.reading.value)
        // Within a second of the last refresh, but the light was just decided.
        now = 2 * STEP
        quick.onLuma(8f)
        assertEquals(RoomLightReading(meanLuma = 8, light = RoomLight.DARK), quick.reading.value)
        assertEquals(true, quick.isDark.value)
    }

    @Test
    fun `no samples, no signal`() {
        assertNull(monitor.isDark.value)
        assertEquals(RoomLightReading(), monitor.reading.value)
        assertTrue(logs.isEmpty())
    }

    @Test
    fun `the debug text`() {
        assertEquals("light -", RoomLightReading().debugText())
        assertEquals("light 30 (warming up)", RoomLightReading(meanLuma = 30).debugText())
        assertEquals("light 37 (bright)", RoomLightReading(meanLuma = 37, light = RoomLight.BRIGHT).debugText())
        assertEquals("light 8 (dark)", RoomLightReading(meanLuma = 8, light = RoomLight.DARK).debugText())
    }
}
