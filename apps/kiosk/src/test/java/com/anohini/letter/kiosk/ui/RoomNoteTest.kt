package com.anohini.letter.kiosk.ui

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.ProcessingSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class RoomNoteTest {

    private val zone = ZoneId.of("Asia/Tokyo")

    private fun entry(source: CaptionSource) = CaptionEntry(
        id = "c1",
        capturedAtMillis = LocalDateTime.of(2026, 11, 20, 10, 42).atZone(zone).toInstant().toEpochMilli(),
        text = "Teruko came back from the field.",
        source = source
    )

    @Test
    fun `the latest caption shows its text, time and route`() {
        val note = roomNoteFor(entry(CaptionSource.ON_DEVICE), CameraAccess.GRANTED, zone)
        assertEquals("Teruko came back from the field.", note.text)
        assertEquals("10:42", note.timeLabel)
        assertEquals(ProcessingSource.ON_DEVICE, note.source)
        assertFalse(note.calm)
    }

    @Test
    fun `a cloud caption carries the cloud route`() {
        assertEquals(ProcessingSource.IN_CLOUD, roomNoteFor(entry(CaptionSource.IN_CLOUD), CameraAccess.GRANTED, zone).source)
    }

    @Test
    fun `no caption yet is a calm note without time or route`() {
        val note = roomNoteFor(null, CameraAccess.GRANTED, zone)
        assertEquals("The first note of the day will appear here.", note.text)
        assertNull(note.timeLabel)
        assertNull(note.source)
        assertTrue(note.calm)
    }

    @Test
    fun `camera access off wins over an older caption`() {
        val note = roomNoteFor(entry(CaptionSource.ON_DEVICE), CameraAccess.DENIED, zone)
        assertTrue(note.calm)
        assertTrue(note.text.startsWith("Camera access is off"))
        assertNull(note.source)
    }

    @Test
    fun `the stitched route word names where the note was written`() {
        assertEquals("On device", routeWordText(NoteRoute.ON_DEVICE))
        assertEquals("On cloud", routeWordText(NoteRoute.CLOUD))
        assertNull(routeWordText(NoteRoute.NONE))
    }

    @Test
    fun `TalkBack hears where the note was written`() {
        assertEquals("Written on this device", routeWordDescription(NoteRoute.ON_DEVICE))
        assertEquals("Written in the cloud", routeWordDescription(NoteRoute.CLOUD))
        assertNull(routeWordDescription(NoteRoute.NONE))
        assertEquals("Writing a note", WRITING_DESCRIPTION)
    }

    @Test
    fun `the header shows the time and route of the latest caption`() {
        val note = roomNoteFor(entry(CaptionSource.IN_CLOUD), CameraAccess.GRANTED, zone)
        assertEquals(NoteHeader(timeLabel = "10:42", writing = false, route = NoteRoute.CLOUD), noteHeaderFor(note, isCaptioning = false))
    }

    @Test
    fun `while a note is written the route stays the last note's route`() {
        val note = roomNoteFor(entry(CaptionSource.ON_DEVICE), CameraAccess.GRANTED, zone)
        assertEquals(NoteHeader(timeLabel = "10:42", writing = true, route = NoteRoute.ON_DEVICE), noteHeaderFor(note, isCaptioning = true))
    }

    @Test
    fun `a calm note has no time and no route, and can still show writing`() {
        val calm = roomNoteFor(null, CameraAccess.GRANTED, zone)
        assertEquals(NoteHeader(timeLabel = null, writing = false, route = NoteRoute.NONE), noteHeaderFor(calm, isCaptioning = false))
        assertEquals(NoteHeader(timeLabel = null, writing = true, route = NoteRoute.NONE), noteHeaderFor(calm, isCaptioning = true))
    }
}
