package com.anohini.letter.kiosk.night

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The analyzer samples a frame this often. */
private const val STEP = 250L

private const val DARK = 8f
private const val BRIGHT = 90f
private const val MID = 30f

class RoomLightTest {

    /** Feeds [luma] every [STEP] from [fromMillis] to [toMillis] (both included). */
    private fun RoomLightState.feed(luma: Float, fromMillis: Long, toMillis: Long): RoomLightState =
        (fromMillis..toMillis step STEP).fold(this) { state, now -> nextRoomLight(state, luma, now) }

    /** A state already decided [light], its last sample at [atMillis]. */
    private fun settled(light: RoomLight, atMillis: Long = 0L): RoomLightState =
        RoomLightState(light = light, lastSampleAtMillis = atMillis)

    @Test
    fun `unknown before the first decision`() {
        assertNull(RoomLightState().light)
        assertNull(RoomLightState().feed(DARK, 0L, LIGHT_WARMUP_MILLIS - STEP).light)
    }

    @Test
    fun `a dark start is decided dark after the warm-up, not after the dark hold`() {
        val state = RoomLightState().feed(DARK, 0L, LIGHT_WARMUP_MILLIS)
        assertEquals(RoomLight.DARK, state.light)
        assertNull(state.pendingSinceMillis)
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
    fun `one sample that is not dark during the warm-up makes it bright`() {
        val state = RoomLightState()
            .feed(DARK, 0L, 4_000L)
            .feed(BRIGHT, 4_250L, 4_250L)
            .feed(DARK, 4_500L, LIGHT_WARMUP_MILLIS)
        assertEquals(RoomLight.BRIGHT, state.light)
    }

    @Test
    fun `a gap in the warm-up restarts it from the next sample`() {
        val beforeGap = RoomLightState().feed(DARK, 0L, 4_000L)
        val resumedAt = 4_000L + MAX_LIGHT_SAMPLE_GAP_MILLIS + 1_000L
        val almost = beforeGap.feed(DARK, resumedAt, resumedAt + LIGHT_WARMUP_MILLIS - STEP)
        assertNull(almost.light)
        assertEquals(RoomLight.DARK, almost.feed(DARK, resumedAt + LIGHT_WARMUP_MILLIS, resumedAt + LIGHT_WARMUP_MILLIS).light)
    }

    @Test
    fun `dark for the dark hold turns a bright room dark`() {
        val almost = settled(RoomLight.BRIGHT).feed(DARK, STEP, DARK_HOLD_MILLIS)
        assertEquals(RoomLight.BRIGHT, almost.light)
        assertEquals(RoomLight.DARK, almost.feed(DARK, DARK_HOLD_MILLIS + STEP, DARK_HOLD_MILLIS + STEP).light)
    }

    @Test
    fun `a dark blip shorter than the hold keeps the room bright`() {
        val state = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, 30_000L)
            .feed(BRIGHT, 30_250L, 30_250L)
            .feed(DARK, 30_500L, 80_000L)
        // 80 s after the first dark sample, but the dark run started again at 30.5 s.
        assertEquals(RoomLight.BRIGHT, state.light)
        assertEquals(30_500L, state.pendingSinceMillis)
    }

    @Test
    fun `values between the thresholds keep the state and reset a pending switch`() {
        val bright = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, 50_000L)
            .feed(MID, 50_250L, 50_250L)
        assertEquals(RoomLight.BRIGHT, bright.light)
        assertNull(bright.pendingSinceMillis)
        assertEquals(RoomLight.BRIGHT, bright.feed(DARK, 50_500L, 100_000L).light)

        val dark = settled(RoomLight.DARK).feed(MID, STEP, 10 * BRIGHT_HOLD_MILLIS)
        assertEquals(RoomLight.DARK, dark.light)
        assertNull(dark.pendingSinceMillis)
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

    @Test
    fun `a gap in the samples restarts the hold from the next sample`() {
        val resumedAt = 40_000L + MAX_LIGHT_SAMPLE_GAP_MILLIS + 25_000L
        val state = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, 40_000L)
            // The camera paused (a caption, a face request, the app in the background).
            .feed(DARK, resumedAt, resumedAt + DARK_HOLD_MILLIS - STEP)
        assertEquals(RoomLight.BRIGHT, state.light)
        assertEquals(resumedAt, state.pendingSinceMillis)
        assertEquals(RoomLight.DARK, state.feed(DARK, resumedAt + DARK_HOLD_MILLIS, resumedAt + DARK_HOLD_MILLIS).light)
    }

    @Test
    fun `a short pause in the samples still counts`() {
        val resumedAt = 30_000L + MAX_LIGHT_SAMPLE_GAP_MILLIS
        val state = settled(RoomLight.BRIGHT)
            .feed(DARK, STEP, 30_000L)
            .feed(DARK, resumedAt, DARK_HOLD_MILLIS + STEP)
        assertEquals(RoomLight.DARK, state.light)
    }

    @Test
    fun `bright for the bright hold after dark turns the room bright`() {
        val almost = settled(RoomLight.DARK).feed(BRIGHT, STEP, BRIGHT_HOLD_MILLIS)
        assertEquals(RoomLight.DARK, almost.light)
        assertEquals(RoomLight.BRIGHT, almost.feed(BRIGHT, BRIGHT_HOLD_MILLIS + STEP, BRIGHT_HOLD_MILLIS + STEP).light)
    }

    @Test
    fun `a whole night - dark, then the morning light`() {
        val night = RoomLightState().feed(BRIGHT, 0L, 60_000L).feed(DARK, 60_250L, 200_000L)
        assertEquals(RoomLight.DARK, night.light)
        val morning = night.feed(BRIGHT, 200_250L, 200_000L + BRIGHT_HOLD_MILLIS + STEP)
        assertEquals(RoomLight.BRIGHT, morning.light)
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
}
