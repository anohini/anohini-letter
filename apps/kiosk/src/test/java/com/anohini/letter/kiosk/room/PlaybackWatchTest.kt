package com.anohini.letter.kiosk.room

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackWatchTest {

    private fun at(positionMs: Long, index: Int = 0, id: String = "ano_d_to_r21") = PlaybackPlace(index, id, positionMs)
    private fun moving(place: PlaybackPlace) = PlaybackLook(shouldMove = true, failed = false, place = place)
    private fun resting(place: PlaybackPlace) = PlaybackLook(shouldMove = false, failed = false, place = place)
    private fun failed(place: PlaybackPlace, shouldMove: Boolean) = PlaybackLook(shouldMove = shouldMove, failed = true, place = place)

    /** The watch after [looks], one per second from time 0. */
    private fun watched(vararg looks: PlaybackLook): PlaybackWatch =
        looks.foldIndexed(PlaybackWatch()) { second, watch, look -> watch.next(look, second * 1_000L) }

    @Test
    fun `a player that moves is never stuck`() {
        val looks = (0L..20L).map { moving(at(it * 1_000L)) }
        assertFalse(watched(*looks.toTypedArray()).stuck)
    }

    @Test
    fun `a move to the next clip at the same position is a move`() {
        val looks = (0..20).map { moving(at(0L, index = it % 2, id = "clip$it")) }
        assertFalse(watched(*looks.toTypedArray()).stuck)
    }

    @Test
    fun `a player that should move and stands still for the stall time is stuck`() {
        val still = moving(at(3_000L))
        val looks = List((PLAYBACK_STALL_MILLIS / 1_000L).toInt()) { still }
        assertFalse("not yet", watched(*looks.toTypedArray()).stuck)
        assertTrue(watched(*(looks + still).toTypedArray()).stuck)
    }

    @Test
    fun `a rest or a stopped activity is never stuck, and the wait starts over after it`() {
        val place = at(3_000L)
        val restLooks = List(20) { resting(place) }
        assertFalse(watched(*restLooks.toTypedArray()).stuck)
        val stillAfterRest = restLooks + List((PLAYBACK_STALL_MILLIS / 1_000L).toInt()) { moving(place) }
        assertFalse("the stall time counts from the first look that should move", watched(*stillAfterRest.toTypedArray()).stuck)
        assertTrue(watched(*(stillAfterRest + moving(place)).toTypedArray()).stuck)
    }

    @Test
    fun `a failed player is stuck after the stall time, even at rest`() {
        val place = at(0L)
        val looks = List((PLAYBACK_STALL_MILLIS / 1_000L).toInt() + 1) { failed(place, shouldMove = false) }
        assertTrue(watched(*looks.toTypedArray()).stuck)
    }
}
