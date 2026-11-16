package com.anohini.letter.kiosk.motion

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionDetectorTest {

    private val config = MotionConfig(
        pixelDiffThreshold = 25,
        minMeanDiff = 2.0,
        minChangedFraction = 0.02,
        cooldownMillis = 3_000L
    )
    private val detector = MotionDetector(config)

    private fun frame(width: Int = 40, height: Int = 30, value: (Int) -> Int): LumaFrame =
        LumaFrame(width, height, ByteArray(width * height) { i -> value(i).toByte() })

    private fun uniform(value: Int) = frame { value }

    @Test
    fun `first frame never reports motion`() {
        val decision = detector.evaluate(MotionState(), uniform(100), nowMillis = 0L)
        assertFalse(decision.motion)
    }

    @Test
    fun `static frame reports no motion`() {
        val first = detector.evaluate(MotionState(), uniform(100), 0L)
        val second = detector.evaluate(first.state, uniform(100), 500L)
        assertFalse(second.motion)
    }

    @Test
    fun `large change reports motion`() {
        val first = detector.evaluate(MotionState(), uniform(60), 0L)
        // Left half of the frame becomes much brighter (a person walking in).
        val moved = frame { i -> if (i % 40 < 20) 200 else 60 }
        val second = detector.evaluate(first.state, moved, 500L)
        assertTrue(second.motion)
    }

    @Test
    fun `tiny sensor noise reports no motion`() {
        val first = detector.evaluate(MotionState(), uniform(100), 0L)
        val noisy = frame { i -> 100 + (i % 7) - 3 }
        val second = detector.evaluate(first.state, noisy, 500L)
        assertFalse(second.motion)
    }

    @Test
    fun `a few strongly changed pixels below the fraction report no motion`() {
        val first = detector.evaluate(MotionState(), uniform(100), 0L)
        // 5 of 1200 pixels (0.4%) change by a lot.
        val speck = frame { i -> if (i < 5) 255 else 100 }
        val second = detector.evaluate(first.state, speck, 500L)
        assertFalse(second.motion)
    }

    @Test
    fun `luma is treated as unsigned`() {
        // 0x80 (128) vs 0x7F (127) is a 1-level change, not a 255-level change.
        val first = detector.evaluate(MotionState(), uniform(127), 0L)
        val second = detector.evaluate(first.state, uniform(128), 500L)
        assertFalse(second.motion)
    }

    @Test
    fun `one movement inside the cooldown is a single event`() {
        val a = uniform(60)
        val b = uniform(200)
        val s1 = detector.evaluate(MotionState(), a, 0L)
        val s2 = detector.evaluate(s1.state, b, 500L)
        val s3 = detector.evaluate(s2.state, a, 1_000L)
        assertTrue(s2.motion)
        assertFalse(s3.motion)
    }

    @Test
    fun `motion after the cooldown is a new event`() {
        val a = uniform(60)
        val b = uniform(200)
        val s1 = detector.evaluate(MotionState(), a, 0L)
        val s2 = detector.evaluate(s1.state, b, 500L)
        val s3 = detector.evaluate(s2.state, a, 3_500L)
        assertTrue(s2.motion)
        assertTrue(s3.motion)
    }

    @Test
    fun `frame size change resets the reference without reporting motion`() {
        val s1 = detector.evaluate(MotionState(), uniform(60), 0L)
        val s2 = detector.evaluate(s1.state, frame(width = 20, height = 15) { 200 }, 500L)
        assertFalse(s2.motion)
        assertNull(s2.state.lastMotionAtMillis)
    }

    @Test
    fun `evaluating does not mutate the previous state`() {
        val initial = MotionState()
        detector.evaluate(initial, uniform(60), 0L)
        assertNull(initial.previous)
        assertNull(initial.lastMotionAtMillis)
    }
}
