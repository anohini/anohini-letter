package com.anohini.letter.kiosk.night

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The analyzer samples a frame this often. */
private const val STEP = 250L

/** Lights off and a lit room (the Pixel, 2026-11-28: 11-44 and 118-160), and a value between the thresholds. */
private const val DARK = 8f
private const val BRIGHT = 150f
private const val MID = (DARK_LUMA + BRIGHT_LUMA) / 2

/** The smoothed luma has followed a step change of the light by then (three time constants). */
private const val SETTLE = 3 * LIGHT_SMOOTHING_MILLIS

/** A caption in flight: the analyzer skips frames for this long. */
private const val CAPTION_PAUSE = 8_000L

class RoomLightTest {

    /** Feeds [luma] every [STEP] from [fromMillis] to [toMillis] (both included). */
    private fun RoomLightState.feed(luma: Float, fromMillis: Long, toMillis: Long): RoomLightState =
        (fromMillis..toMillis step STEP).fold(this) { state, now -> nextRoomLight(state, luma, now) }

    /** A state already decided [light], its last sample at [atMillis] (no smoothed luma yet). */
    private fun settled(light: RoomLight, atMillis: Long = 0L): RoomLightState =
        RoomLightState(light = light, lastSampleAtMillis = atMillis)

    @Test
    fun `the room turns dark, and light again, after 20 s each (owner, 2026-11-28)`() {
        assertEquals(20_000L, DARK_HOLD_MILLIS)
        assertEquals(20_000L, BRIGHT_HOLD_MILLIS)
    }

    // Smoothing

    @Test
    fun `the first sample is taken as it is`() {
        assertEquals(BRIGHT, smoothLuma(previous = null, meanLuma = BRIGHT, elapsedMillis = 0L, smoothingMillis = 2_000L))
        assertEquals(BRIGHT, nextRoomLight(RoomLightState(), BRIGHT, 0L).smoothedLuma)
    }

    @Test
    fun `the average moves by 1 - exp(-dt over tau) toward the sample`() {
        // One time constant: e^-1 of the way is left.
        assertEquals(100f * 0.36787945f, smoothLuma(100f, 0f, elapsedMillis = 2_000L, smoothingMillis = 2_000L), 0.001f)
        // One frame (250 ms of 2 s): 1 - e^-0.125 = 0.1175 of the way.
        assertEquals(90f - 82f * 0.117503f, smoothLuma(90f, 8f, elapsedMillis = 250L, smoothingMillis = 2_000L), 0.001f)
        assertEquals(50f, smoothLuma(50f, 50f, elapsedMillis = 250L, smoothingMillis = 2_000L))
    }

    @Test
    fun `the real time between samples is used`() {
        val fourFrames = (1..4).fold(90f) { luma, _ -> smoothLuma(luma, 8f, 250L, 2_000L) }
        assertEquals(smoothLuma(90f, 8f, 1_000L, 2_000L), fourFrames, 0.001f)
    }

    @Test
    fun `after a long pause the average jumps to the new sample`() {
        assertEquals(8f, smoothLuma(90f, 8f, elapsedMillis = 60_000L, smoothingMillis = 2_000L), 0.001f)
        val state = nextRoomLight(RoomLightState(smoothedLuma = 90f, lastSampleAtMillis = 0L), 8f, 60_000L)
        assertEquals(8f, state.smoothedLuma!!, 0.001f)
    }

    @Test
    fun `no time, no change, and no smoothing takes the sample`() {
        assertEquals(90f, smoothLuma(90f, 8f, elapsedMillis = 0L, smoothingMillis = 2_000L))
        assertEquals(8f, smoothLuma(90f, 8f, elapsedMillis = 250L, smoothingMillis = 0L))
    }

    // Warm-up

    @Test
    fun `unknown before the first decision`() {
        assertNull(RoomLightState().light)
        assertNull(RoomLightState().feed(DARK, 0L, LIGHT_WARMUP_MILLIS - STEP).light)
    }

    @Test
    fun `a dark start is decided dark after the warm-up, not after the dark hold`() {
        val state = RoomLightState().feed(DARK, 0L, LIGHT_WARMUP_MILLIS)
        assertEquals(RoomLight.DARK, state.light)
        assertNull(state.pendingMillis)
    }

    @Test
    fun `a bright start is decided bright after the warm-up`() {
        assertEquals(RoomLight.BRIGHT, RoomLightState().feed(BRIGHT, 0L, LIGHT_WARMUP_MILLIS).light)
    }

    @Test
    fun `a start between the thresholds is bright`() {
        assertEquals(RoomLight.BRIGHT, RoomLightState().feed(MID, 0L, LIGHT_WARMUP_MILLIS).light)
    }

    @Test
    fun `one bright frame during a dark warm-up keeps it dark`() {
        val state = RoomLightState()
            .feed(DARK, 0L, 4_000L)
            .feed(BRIGHT, 4_250L, 4_250L)
            .feed(DARK, 4_500L, LIGHT_WARMUP_MILLIS)
        assertEquals(RoomLight.DARK, state.light)
    }

    @Test
    fun `the smoothed luma at the end of the warm-up decides`() {
        val half = LIGHT_WARMUP_MILLIS / 2
        val lightsOff = RoomLightState().feed(BRIGHT, 0L, half).feed(DARK, half + STEP, LIGHT_WARMUP_MILLIS)
        assertEquals(RoomLight.DARK, lightsOff.light)
        val lightsOn = RoomLightState().feed(DARK, 0L, half).feed(BRIGHT, half + STEP, LIGHT_WARMUP_MILLIS)
        assertEquals(RoomLight.BRIGHT, lightsOn.light)
    }

    @Test
    fun `a pause in the warm-up pauses it, counting one sample step at most`() {
        val pausedAt = 4_000L
        val resumedAt = pausedAt + CAPTION_PAUSE
        val decidedAt = resumedAt + LIGHT_WARMUP_MILLIS - pausedAt - MAX_LIGHT_SAMPLE_STEP_MILLIS
        val almost = RoomLightState().feed(DARK, 0L, pausedAt).feed(DARK, resumedAt, decidedAt - STEP)
        assertNull(almost.light)
        assertEquals(RoomLight.DARK, almost.feed(DARK, decidedAt, decidedAt).light)
    }

    // Holds

    @Test
    fun `dark for the dark hold turns a bright room dark`() {
        val almost = settled(RoomLight.BRIGHT).feed(DARK, STEP, DARK_HOLD_MILLIS)
        assertEquals(RoomLight.BRIGHT, almost.light)
        assertEquals(RoomLight.DARK, almost.feed(DARK, DARK_HOLD_MILLIS + STEP, DARK_HOLD_MILLIS + STEP).light)
    }

    @Test
    fun `bright for the bright hold after dark turns the room bright`() {
        val almost = settled(RoomLight.DARK).feed(BRIGHT, STEP, BRIGHT_HOLD_MILLIS)
        assertEquals(RoomLight.DARK, almost.light)
        assertEquals(RoomLight.BRIGHT, almost.feed(BRIGHT, BRIGHT_HOLD_MILLIS + STEP, BRIGHT_HOLD_MILLIS + STEP).light)
    }

    @Test
    fun `dark shorter than the hold keeps the room bright, and the light back cancels it`() {
        val darkUntil = DARK_HOLD_MILLIS / 2
        val brightUntil = darkUntil + LIGHT_SMOOTHING_MILLIS
        val state = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, darkUntil)
            .feed(BRIGHT, darkUntil + STEP, brightUntil)
        assertEquals(RoomLight.BRIGHT, state.light)
        assertNull(state.pendingMillis)
        // Longer than the hold since the first dark frame, but the dark run started again.
        assertEquals(RoomLight.BRIGHT, state.feed(DARK, brightUntil + STEP, brightUntil + DARK_HOLD_MILLIS).light)
    }

    @Test
    fun `a 1 s dark dip does not break the bright hold`() {
        val dipFrom = BRIGHT_HOLD_MILLIS / 2
        val dipUntil = dipFrom + 1_000L - STEP
        val almost = settled(RoomLight.DARK)
            .feed(BRIGHT, STEP, dipFrom - STEP)
            // Someone close to the camera, or auto exposure hunting; smoothed, it stays above
            // BRIGHT_LUMA (8 + 142 * e^-0.5 = 94).
            .feed(DARK, dipFrom, dipUntil)
            .feed(BRIGHT, dipUntil + STEP, BRIGHT_HOLD_MILLIS)
        assertEquals(RoomLight.DARK, almost.light)
        assertEquals(RoomLight.BRIGHT, almost.feed(BRIGHT, BRIGHT_HOLD_MILLIS + STEP, BRIGHT_HOLD_MILLIS + STEP).light)
    }

    @Test
    fun `5 s of dark in front of the camera breaks the bright hold`() {
        val dipFrom = BRIGHT_HOLD_MILLIS / 2
        val dipUntil = dipFrom + 5_000L - STEP
        val afterDip = settled(RoomLight.DARK)
            .feed(BRIGHT, STEP, dipFrom - STEP)
            .feed(DARK, dipFrom, dipUntil)
        assertEquals(RoomLight.DARK, afterDip.light)
        assertNull(afterDip.pendingMillis)
        // Where the hold would have ended without the dip: still dark, the hold started again.
        val atOldEnd = afterDip.feed(BRIGHT, dipUntil + STEP, BRIGHT_HOLD_MILLIS + STEP)
        assertEquals(RoomLight.DARK, atOldEnd.light)
        assertEquals(RoomLight.BRIGHT, atOldEnd.feed(BRIGHT, BRIGHT_HOLD_MILLIS + 2 * STEP, dipUntil + BRIGHT_HOLD_MILLIS + SETTLE).light)
    }

    @Test
    fun `values between the thresholds keep the state and cancel a pending switch`() {
        val midFrom = DARK_HOLD_MILLIS / 2
        val midUntil = midFrom + SETTLE
        val bright = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, midFrom - STEP)
            .feed(MID, midFrom, midUntil)
        assertEquals(RoomLight.BRIGHT, bright.light)
        assertNull(bright.pendingMillis)
        assertEquals(RoomLight.BRIGHT, bright.feed(DARK, midUntil + STEP, midUntil + DARK_HOLD_MILLIS).light)

        val dark = settled(RoomLight.DARK).feed(MID, STEP, 10 * BRIGHT_HOLD_MILLIS)
        assertEquals(RoomLight.DARK, dark.light)
        assertNull(dark.pendingMillis)
    }

    @Test
    fun `hysteresis - a dark room needs more than the bright threshold to turn bright`() {
        val long = 10 * BRIGHT_HOLD_MILLIS
        assertEquals(RoomLight.DARK, settled(RoomLight.DARK).feed(BRIGHT_LUMA, STEP, long).light)
        assertEquals(RoomLight.DARK, settled(RoomLight.DARK).feed(DARK_LUMA + 1f, STEP, long).light)
        assertEquals(RoomLight.BRIGHT, settled(RoomLight.DARK).feed(BRIGHT_LUMA + 1f, STEP, long).light)
    }

    @Test
    fun `hysteresis - a bright room needs less than the dark threshold to turn dark`() {
        val long = 10 * DARK_HOLD_MILLIS
        assertEquals(RoomLight.BRIGHT, settled(RoomLight.BRIGHT).feed(DARK_LUMA, STEP, long).light)
        assertEquals(RoomLight.BRIGHT, settled(RoomLight.BRIGHT).feed(BRIGHT_LUMA - 1f, STEP, long).light)
        assertEquals(RoomLight.DARK, settled(RoomLight.BRIGHT).feed(DARK_LUMA - 1f, STEP, long).light)
    }

    // Pauses in the samples

    @Test
    fun `a caption pause in the bright hold pauses it - bright after 20 s of observed bright`() {
        val pausedAt = BRIGHT_HOLD_MILLIS / 2
        val resumedAt = pausedAt + CAPTION_PAUSE
        // Observed so far: the run up to the pause, and one sample step for the pause itself.
        val observed = pausedAt - STEP + MAX_LIGHT_SAMPLE_STEP_MILLIS
        val switchAt = resumedAt + BRIGHT_HOLD_MILLIS - observed
        val almost = settled(RoomLight.DARK)
            .feed(BRIGHT, STEP, pausedAt)
            .feed(BRIGHT, resumedAt, switchAt - STEP)
        assertEquals(RoomLight.DARK, almost.light)
        assertEquals(BRIGHT_HOLD_MILLIS - STEP, almost.pendingMillis)
        assertEquals(RoomLight.BRIGHT, almost.feed(BRIGHT, switchAt, switchAt).light)
    }

    @Test
    fun `a long pause neither counts nor resets the dark hold`() {
        val pausedAt = DARK_HOLD_MILLIS / 2
        // The app was in the background for five minutes.
        val resumedAt = pausedAt + 300_000L
        val resumed = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, pausedAt)
            .feed(DARK, resumedAt, resumedAt)
        assertEquals(RoomLight.BRIGHT, resumed.light)
        assertEquals(pausedAt - STEP + MAX_LIGHT_SAMPLE_STEP_MILLIS, resumed.pendingMillis)
    }

    @Test
    fun `a pause after which the light has changed cancels the pending switch`() {
        val pausedAt = DARK_HOLD_MILLIS / 2
        val state = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, pausedAt)
            .feed(BRIGHT, pausedAt + CAPTION_PAUSE, pausedAt + CAPTION_PAUSE)
        assertEquals(RoomLight.BRIGHT, state.light)
        assertNull(state.pendingMillis)
    }

    @Test
    fun `a lit room with captions and single dark frames turns bright on observed time (the Pixel morning)`() {
        // On the device the old rule took about 6 minutes: every caption pause and every dark frame restarted the hold.
        val round = 7_000L
        fun RoomLightState.litRound(from: Long): RoomLightState = this
            .feed(BRIGHT, from, from + 4_000L)
            .feed(DARK, from + 4_000L + STEP, from + 4_000L + STEP)
            .feed(BRIGHT, from + 4_000L + 2 * STEP, from + round)
        val roundEvery = round + CAPTION_PAUSE
        val twoRounds = settled(RoomLight.DARK).litRound(STEP).litRound(STEP + roundEvery)
        assertEquals(RoomLight.DARK, twoRounds.light)
        assertEquals(RoomLight.BRIGHT, twoRounds.litRound(STEP + 2 * roundEvery).light)
    }

    // Whole runs and the state

    @Test
    fun `a whole night - dark, then the morning light`() {
        val evening = LIGHT_WARMUP_MILLIS + 50_000L
        val dawn = evening + STEP + DARK_HOLD_MILLIS + SETTLE
        val night = RoomLightState().feed(BRIGHT, 0L, evening).feed(DARK, evening + STEP, dawn)
        assertEquals(RoomLight.DARK, night.light)
        val morning = night.feed(BRIGHT, dawn + STEP, dawn + BRIGHT_HOLD_MILLIS + SETTLE)
        assertEquals(RoomLight.BRIGHT, morning.light)
    }

    @Test
    fun `the pending switch and its remaining observed time`() {
        assertNull(pendingRoomLight(RoomLightState()))
        assertNull(pendingRoomLight(RoomLightState().feed(DARK, 0L, 4_000L)))
        assertNull(pendingRoomLight(settled(RoomLight.BRIGHT)))
        val dark = settled(RoomLight.DARK).feed(BRIGHT, STEP, 12_000L + STEP)
        assertEquals(PendingRoomLight(RoomLight.BRIGHT, BRIGHT_HOLD_MILLIS - 12_000L), pendingRoomLight(dark))
        val bright = settled(RoomLight.BRIGHT).feed(DARK, STEP, 5_000L + STEP)
        assertEquals(PendingRoomLight(RoomLight.DARK, DARK_HOLD_MILLIS - 5_000L), pendingRoomLight(bright))
    }

    @Test
    fun `the last sample time is kept and the input state is not changed`() {
        val start = settled(RoomLight.BRIGHT)
        val next = nextRoomLight(start, DARK, 1_000L)
        assertEquals(1_000L, next.lastSampleAtMillis)
        assertEquals(settled(RoomLight.BRIGHT), start)
    }

    @Test
    fun `the config is used instead of the defaults`() {
        val config = RoomLightConfig(darkLuma = 100f, brightLuma = 200f, darkHoldMillis = 0L)
        val state = nextRoomLight(settled(RoomLight.BRIGHT), 90f, STEP, config)
        assertEquals(RoomLight.DARK, state.light)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the dark threshold may not be above the bright one`() {
        RoomLightConfig(darkLuma = 50f, brightLuma = 40f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the smoothing time may not be negative`() {
        RoomLightConfig(smoothingMillis = -1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the sample step must be positive`() {
        RoomLightConfig(maxSampleStepMillis = 0L)
    }
}
