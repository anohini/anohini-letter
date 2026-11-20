package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import org.junit.Assert.assertEquals
import org.junit.Test

class PoseMarkTest {

    private val director = AnoDirector()

    private fun marks(): Map<AnoPose, PoseMark> =
        AnoPose.entries.associateWith { poseMarkFor(it, director.state.value) }.filterValues { it != PoseMark.NONE }

    @Test
    fun `resting in idle marks only idle as current`() {
        assertEquals(mapOf(AnoPose.IDLE to PoseMark.CURRENT), marks())
    }

    @Test
    fun `a requested pose she has not reached is pending, the pose she is in stays current`() {
        director.request(AnoPose.TEA)
        assertEquals(mapOf(AnoPose.IDLE to PoseMark.CURRENT, AnoPose.TEA to PoseMark.PENDING), marks())
    }

    @Test
    fun `the latest request is the only pending one`() {
        director.request(AnoPose.TEA)
        director.request(AnoPose.NAP)
        assertEquals(mapOf(AnoPose.IDLE to PoseMark.CURRENT, AnoPose.NAP to PoseMark.PENDING), marks())
    }

    @Test
    fun `pills tell TalkBack the pose state`() {
        assertEquals("Current pose", poseStateDescription(PoseMark.CURRENT))
        assertEquals("On her way", poseStateDescription(PoseMark.PENDING))
        assertEquals(null, poseStateDescription(PoseMark.NONE))
    }
}
