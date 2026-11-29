package com.anohini.letter.kiosk.ui

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.KioskMessage
import com.anohini.letter.kiosk.SentNote
import com.anohini.letter.kiosk.caption.WrittenNoteRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RoomCardMessageTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = ZonedDateTime.of(2026, 11, 20, 10, 42, 0, 0, zone)
    private val haruto = KioskMessage(from = "Haruto", text = "We won on Sunday!")

    private fun sentMinutesAgo(minutes: Long, source: CaptionSource = CaptionSource.ON_DEVICE) =
        SentNote(atMillis = now.minusMinutes(minutes).toInstant().toEpochMilli(), source = source)

    private fun message(
        family: KioskMessage? = null,
        lastSent: SentNote? = null,
        cameraAccess: CameraAccess = CameraAccess.GRANTED
    ) = roomCardMessageFor(cameraAccess, family, lastSent, now)

    @Test
    fun `family words come first`() {
        assertEquals(RoomCardMessage.Family(haruto), message(family = haruto, lastSent = sentMinutesAgo(1)))
    }

    @Test
    fun `right after a note is sent the card says Ano told the family, with the route and time`() {
        assertEquals(
            RoomCardMessage.ToldFamily(route = NoteRoute.CLOUD, timeLabel = "10:40"),
            message(lastSent = sentMinutesAgo(2, CaptionSource.IN_CLOUD))
        )
    }

    @Test
    fun `told your family lasts ten minutes, then the greeting returns`() {
        assertTrue(message(lastSent = sentMinutesAgo(9)) is RoomCardMessage.ToldFamily)
        assertEquals(RoomCardMessage.Greeting("Good morning."), message(lastSent = sentMinutesAgo(10)))
    }

    @Test
    fun `otherwise a greeting`() {
        assertEquals(RoomCardMessage.Greeting("Good morning."), message())
    }

    @Test
    fun `camera access off is said before anything else`() {
        assertEquals(RoomCardMessage.CameraOff, message(family = haruto, cameraAccess = CameraAccess.DENIED))
    }

    @Test
    fun `greetings follow the time of day`() {
        assertEquals("Good morning.", greetingFor(LocalTime.of(4, 0)))
        assertEquals("Good morning.", greetingFor(LocalTime.of(11, 59)))
        assertEquals("Good afternoon.", greetingFor(LocalTime.NOON))
        assertEquals("Good afternoon.", greetingFor(LocalTime.of(17, 59)))
        assertEquals("Good evening.", greetingFor(LocalTime.of(18, 0)))
        assertEquals("Good evening.", greetingFor(LocalTime.of(3, 59)))
    }

    @Test
    fun `the card shows words for Teruko, never the note`() {
        val told = message(lastSent = sentMinutesAgo(1))
        assertEquals("Ano told your family.", told.body)
        assertEquals("We won on Sunday!", RoomCardMessage.Family(haruto).body)
        assertEquals("From Haruto", RoomCardMessage.Family(haruto).label)
    }

    @Test
    fun `only the told message carries a route and a time`() {
        val told = message(lastSent = sentMinutesAgo(1))
        assertEquals(NoteRoute.ON_DEVICE, told.route)
        assertEquals("10:41", told.label)
        assertEquals(NoteRoute.NONE, message().route)
        assertNull(message().label)
        assertEquals(NoteRoute.NONE, RoomCardMessage.Family(haruto).route)
    }

    @Test
    fun `words without a name are from your family`() {
        val unnamed = RoomCardMessage.Family(KioskMessage(from = null, text = "See you on Saturday."))
        assertEquals("From your family", unnamed.label)
        assertEquals("See you on Saturday.", unnamed.body)
    }

    @Test
    fun `the patch under the clock is the route of the last note, none before the first`() {
        assertEquals(NoteRoute.NONE, lastNoteRoute(null, earlier = null))
        assertEquals(NoteRoute.ON_DEVICE, lastNoteRoute(CaptionEntry("c1", 1L, "Quiet room.", CaptionSource.ON_DEVICE), earlier = null))
        assertEquals(NoteRoute.CLOUD, lastNoteRoute(CaptionEntry("c2", 2L, "Quiet room.", CaptionSource.IN_CLOUD), earlier = null))
    }

    @Test
    fun `after a restart the stored route shows until this run's first note replaces it`() {
        val storedOnDevice = WrittenNoteRoute(CaptionSource.ON_DEVICE, 1L)
        val storedCloud = WrittenNoteRoute(CaptionSource.IN_CLOUD, 1L)
        assertEquals(NoteRoute.ON_DEVICE, lastNoteRoute(null, earlier = storedOnDevice))
        assertEquals(NoteRoute.CLOUD, lastNoteRoute(null, earlier = storedCloud))
        assertEquals(
            "this run's note wins",
            NoteRoute.CLOUD,
            lastNoteRoute(CaptionEntry("c3", 2L, "Quiet room.", CaptionSource.IN_CLOUD), earlier = storedOnDevice)
        )
        assertEquals(
            "even with an earlier time (the clock was set back)",
            NoteRoute.ON_DEVICE,
            lastNoteRoute(CaptionEntry("c4", 0L, "Quiet room.", CaptionSource.ON_DEVICE), earlier = WrittenNoteRoute(CaptionSource.IN_CLOUD, 9L))
        )
    }

    @Test
    fun `route patches are described in words`() {
        assertEquals("Written on this device", routeWordDescription(NoteRoute.ON_DEVICE))
        assertEquals("Written in the cloud", routeWordDescription(NoteRoute.CLOUD))
        assertNull(routeWordDescription(NoteRoute.NONE))
        assertEquals("Writing a note", WRITING_DESCRIPTION)
    }
}
