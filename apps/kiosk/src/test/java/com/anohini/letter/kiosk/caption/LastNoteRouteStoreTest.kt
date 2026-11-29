package com.anohini.letter.kiosk.caption

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastNoteRouteStoreTest {

    @Test
    fun `a note's route is its source and capture time, never its text`() {
        val entry = CaptionEntry("c1", 1_700L, "Quiet room.", CaptionSource.ON_DEVICE)
        assertEquals(WrittenNoteRoute(CaptionSource.ON_DEVICE, 1_700L), entry.writtenRoute())
    }

    @Test
    fun `a stored route reads back`() {
        assertEquals(WrittenNoteRoute(CaptionSource.ON_DEVICE, 5L), decodeWrittenRoute("ON_DEVICE", 5L))
        assertEquals(WrittenNoteRoute(CaptionSource.IN_CLOUD, 6L), decodeWrittenRoute("IN_CLOUD", 6L))
    }

    @Test
    fun `nothing stored, or a damaged entry, reads as no route`() {
        assertNull("never written", decodeWrittenRoute(null, null))
        assertNull("no time with it", decodeWrittenRoute("ON_DEVICE", null))
        assertNull("no route with the time", decodeWrittenRoute(null, 5L))
        assertNull("not a route", decodeWrittenRoute("SOMEWHERE", 5L))
        assertNull("blank", decodeWrittenRoute("", 5L))
    }

    @Test
    fun `the fake store keeps the last save for the next start`() {
        val store = FakeLastNoteRouteStore()
        assertNull(store.load())
        store.save(WrittenNoteRoute(CaptionSource.ON_DEVICE, 1L))
        store.save(WrittenNoteRoute(CaptionSource.IN_CLOUD, 2L))
        assertEquals(WrittenNoteRoute(CaptionSource.IN_CLOUD, 2L), store.load())
    }
}
