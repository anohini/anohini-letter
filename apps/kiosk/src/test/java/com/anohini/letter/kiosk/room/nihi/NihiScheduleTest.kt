package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.frame.mayStartFramePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NihiScheduleTest {

    /** She rests at her desk with nothing asked for (where the kiosk starts). */
    private val resting: AnoState = AnoDirector(AnoClipGraph).state.value

    private fun mayStart(state: AnoState, night: Boolean = false, writing: Boolean = false) =
        mayStartNihiVisit(state, night = night, writing = writing)

    @Test
    fun `the delay is 5 to 10 minutes, bounds included`() {
        val random = Random(11)
        repeat(200) { assertTrue(nihiVisitDelayMillis(random) in NIHI_DELAY_MIN_MILLIS..NIHI_DELAY_MAX_MILLIS) }
        assertEquals(5 * 60_000L, NIHI_DELAY_MIN_MILLIS)
        assertEquals(10 * 60_000L, NIHI_DELAY_MAX_MILLIS)
    }

    @Test
    fun `the delay reaches both bounds`() {
        val lowest = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextLong(from: Long, until: Long): Long = from
        }
        val highest = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextLong(from: Long, until: Long): Long = until - 1
        }
        assertEquals(NIHI_DELAY_MIN_MILLIS, nihiVisitDelayMillis(lowest))
        assertEquals(NIHI_DELAY_MAX_MILLIS, nihiVisitDelayMillis(highest))
    }

    @Test
    fun `he may come while she rests at her desk by day with nothing going on`() {
        assertTrue(mayStart(resting))
    }

    @Test
    fun `never at night`() {
        assertFalse(mayStart(resting, night = true))
    }

    @Test
    fun `never while a note is being written`() {
        assertFalse(mayStart(resting, writing = true))
    }

    @Test
    fun `never while a plan runs`() {
        val walkIn = requireNotNull(AnoClipGraph.clipNamed("ano_d_to_r21"))
        assertFalse(mayStart(resting.copy(plan = listOf(walkIn))))
    }

    @Test
    fun `never while she moves`() {
        val director = AnoDirector(AnoClipGraph)
        director.request(AnoPose.TEA)
        assertFalse(mayStart(director.state.value))
    }

    @Test
    fun `never while she rests anywhere but at her desk`() {
        val tea = requireNotNull(AnoClipGraph.holdOf(AnoPose.TEA))
        assertFalse(mayStart(resting.copy(playing = tea, target = AnoPose.TEA)))
        assertFalse(mayStart(resting.copy(playing = tea)))
    }

    @Test
    fun `never while something else is asked for`() {
        assertFalse(mayStart(resting.copy(target = AnoPose.NAP)))
    }

    @Test
    fun `never while a request waits, unlike the wall frame`() {
        val waiting = resting.copy(deferred = listOf(AnoPose.WRITE_LETTER))
        assertTrue(mayStartFramePlan(waiting, night = false, writing = false))
        assertFalse(mayStart(waiting))
    }
}
