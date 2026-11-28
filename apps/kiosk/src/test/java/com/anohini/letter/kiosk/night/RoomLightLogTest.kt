package com.anohini.letter.kiosk.night

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomLightLogTest {

    @Test
    fun `the calibration line with a pending switch`() {
        val state = RoomLightState(light = RoomLight.DARK, pendingMillis = BRIGHT_HOLD_MILLIS - 8_000L, smoothedLuma = 130.1f)
        assertEquals(
            "mean luma 132.4 (smoothed 130.1, min 12.0, max 140.3), dark, bright in 8 s",
            calibrationText(132.4f, state, LumaRange(min = 12f, max = 140.3f))
        )
    }

    @Test
    fun `part of a second left counts as a whole one`() {
        val state = RoomLightState(light = RoomLight.BRIGHT, pendingMillis = DARK_HOLD_MILLIS - 8_500L, smoothedLuma = 10f)
        assertEquals(
            "mean luma 9.0 (smoothed 10.0, min 9.0, max 12.0), bright, dark in 9 s",
            calibrationText(9f, state, LumaRange(min = 9f, max = 12f))
        )
    }

    @Test
    fun `nothing pending, and the warm-up`() {
        val settled = RoomLightState(light = RoomLight.BRIGHT, smoothedLuma = 90f)
        assertEquals("mean luma 90.0 (smoothed 90.0, min 90.0, max 90.0), bright", calibrationText(90f, settled, LumaRange.of(90f)))
        val warmingUp = RoomLightState(pendingMillis = 4_000L, smoothedLuma = 30f)
        assertEquals("mean luma 30.0 (smoothed 30.0, min 30.0, max 30.0), unknown", calibrationText(30f, warmingUp, LumaRange.of(30f)))
    }

    @Test
    fun `the config's hold is used for the remaining time`() {
        val state = RoomLightState(light = RoomLight.DARK, pendingMillis = 1_000L, smoothedLuma = 90f)
        val text = calibrationText(90f, state, LumaRange.of(90f), RoomLightConfig(brightHoldMillis = 5_000L))
        assertEquals("mean luma 90.0 (smoothed 90.0, min 90.0, max 90.0), dark, bright in 4 s", text)
    }

    @Test
    fun `the range takes in each sample without changing the old one`() {
        val first = LumaRange.of(50f)
        val wider = first.including(12f).including(140.3f).including(60f)
        assertEquals(LumaRange(min = 12f, max = 140.3f), wider)
        assertEquals(LumaRange(min = 50f, max = 50f), first)
    }
}
