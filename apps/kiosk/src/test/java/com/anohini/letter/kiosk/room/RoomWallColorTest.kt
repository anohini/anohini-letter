package com.anohini.letter.kiosk.room

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomWallColorTest {

    @Test
    fun `the night poses have the dark wall, every other pose the day wall`() {
        AnoPose.entries.forEach { pose ->
            val expected = if (pose == AnoPose.NIGHT || pose == AnoPose.NIGHT_EMPTY) ROOM_NIGHT_WALL_COLOR else ROOM_WALL_COLOR
            assertEquals(pose.name, expected, roomWallColor(pose))
        }
    }
}
