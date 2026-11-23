package com.anohini.letter.kiosk.room.nihi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NihiMailboxTest {

    @Test
    fun `an empty mailbox has no letters and no due time`() {
        val box = NihiMailbox()
        assertTrue(box.isEmpty)
        assertEquals(0, box.letters)
        assertNull(box.dueAtMillis)
        assertFalse(box.isDue(Long.MAX_VALUE))
    }

    @Test
    fun `the first letter sets the due time`() {
        val box = NihiMailbox().posted(nowMillis = 1_000L, delayMillis = 300_000L)
        assertEquals(1, box.letters)
        assertEquals(301_000L, box.dueAtMillis)
    }

    @Test
    fun `later letters keep the due time of the first`() {
        val box = NihiMailbox().posted(1_000L, 300_000L).posted(60_000L, 600_000L)
        assertEquals(2, box.letters)
        assertEquals(301_000L, box.dueAtMillis)
    }

    @Test
    fun `it is due from the due time on`() {
        val box = NihiMailbox().posted(0L, 300_000L)
        assertFalse(box.isDue(299_999L))
        assertTrue(box.isDue(300_000L))
        assertTrue(box.isDue(900_000L))
    }

    @Test
    fun `collecting empties it`() {
        val box = NihiMailbox().posted(0L, 300_000L).posted(1L, 300_000L).collected()
        assertEquals(NihiMailbox(), box)
    }

    @Test
    fun `a posting after a collection sets a new due time`() {
        val box = NihiMailbox().posted(0L, 300_000L).collected().posted(1_000_000L, 400_000L)
        assertEquals(1_400_000L, box.dueAtMillis)
    }

    @Test
    fun `due by now moves the due time earlier, never later`() {
        val box = NihiMailbox().posted(0L, 300_000L)
        assertEquals(10_000L, box.dueBy(10_000L).dueAtMillis)
        assertEquals(300_000L, box.dueBy(500_000L).dueAtMillis)
        assertEquals(box.letters, box.dueBy(10_000L).letters)
    }

    @Test
    fun `an empty mailbox is never made due`() {
        assertEquals(NihiMailbox(), NihiMailbox().dueBy(10_000L))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `letters need a due time`() {
        NihiMailbox(letters = 1, dueAtMillis = null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `no letters means no due time`() {
        NihiMailbox(letters = 0, dueAtMillis = 5L)
    }
}
