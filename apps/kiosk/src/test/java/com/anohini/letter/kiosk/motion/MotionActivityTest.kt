package com.anohini.letter.kiosk.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MotionActivityTest {

    private var now = 100L
    private val activity = MotionActivity(wallClock = { now })

    @Test
    fun `starts empty`() {
        assertEquals(MotionSnapshot(null, null), activity.snapshot())
    }

    @Test
    fun `the first observed frame marks the observation start`() {
        activity.onFrameObserved()
        now = 200L
        activity.onFrameObserved()
        assertEquals(100L, activity.snapshot().observingSinceMillis)
        assertNull(activity.snapshot().lastMotionAtMillis)
    }

    @Test
    fun `motion records the latest time`() {
        activity.onMotion()
        now = 300L
        activity.onMotion()
        assertEquals(300L, activity.snapshot().lastMotionAtMillis)
    }

    @Test
    fun `motion also counts as observing`() {
        activity.onMotion()
        assertEquals(100L, activity.snapshot().observingSinceMillis)
    }
}
