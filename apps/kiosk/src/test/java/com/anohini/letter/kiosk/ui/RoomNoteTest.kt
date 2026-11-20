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
    fun `route beads are described in words`() {
        assertEquals("On-device", beadDescription(ProcessingSource.ON_DEVICE))
        assertEquals("In the cloud", beadDescription(ProcessingSource.IN_CLOUD))
    }
}
