package com.anohini.letter.kiosk.room

import org.junit.Assert.assertEquals
import org.junit.Test

/** The wall above the video follows what the room shows (its shown phase, as the theme does), not the director. */
class RoomWallColorTest {

    @Test
    fun `by day the day wall, nothing dimmed`() {
        assertEquals(RoomWall(ROOM_WALL_COLOR, dimmed = false), roomWall(night = false, hasNightClips = true))
        assertEquals(RoomWall(ROOM_WALL_COLOR, dimmed = false), roomWall(night = false, hasNightClips = false))
    }

    @Test
    fun `at night the night room's dark wall over its own dark clips, not dimmed`() {
        assertEquals(RoomWall(ROOM_NIGHT_WALL_COLOR, dimmed = false), roomWall(night = true, hasNightClips = true))
    }

    @Test
    fun `at night without the night clips the day clips play on under the day wall, dimmed`() {
        assertEquals(RoomWall(ROOM_WALL_COLOR, dimmed = true), roomWall(night = true, hasNightClips = false))
    }
}
