package com.anohini.letter.kiosk

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.household.HouseholdState
import com.anohini.letter.kiosk.household.PairingCode
import com.anohini.letter.kiosk.letter.LetterStatus
import com.anohini.letter.kiosk.letter.debugText
import com.anohini.letter.kiosk.night.RoomLight
import com.anohini.letter.kiosk.night.RoomLightReading
import com.anohini.letter.kiosk.pipeline.CaptureReason
import com.anohini.letter.kiosk.pipeline.SendOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class KioskUiStateTest {

    private fun entry(n: Int) = CaptionEntry(
        id = "id-$n",
        capturedAtMillis = n.toLong(),
        text = "Someone seems to be busy ($n).",
        source = CaptionSource.ON_DEVICE
    )

    @Test
    fun `initial state is empty and idle`() {
        val state = KioskUiState()
        assertTrue(state.captions.isEmpty())
        assertFalse(state.isCaptioning)
        assertNull(state.lastError)
        assertNull(state.latest)
    }

    @Test
    fun `starting a caption sets the flag without touching captions`() {
        val state = KioskUiState(captions = listOf(entry(1))).captioningStarted()
        assertTrue(state.isCaptioning)
        assertEquals(listOf(entry(1)), state.captions)
    }

    @Test
    fun `new caption goes first, clears the flag and the error`() {
        val state = KioskUiState(captions = listOf(entry(1)), isCaptioning = true, lastError = "boom")
            .withCaption(entry(2))
        assertEquals(listOf(entry(2), entry(1)), state.captions)
        assertEquals(entry(2), state.latest)
        assertFalse(state.isCaptioning)
        assertNull(state.lastError)
    }

    @Test
    fun `caption list is capped`() {
        val state = (1..25).fold(KioskUiState()) { acc, n -> acc.withCaption(entry(n), maxCaptions = 20) }
        assertEquals(20, state.captions.size)
        assertEquals(entry(25), state.captions.first())
        assertEquals(entry(6), state.captions.last())
    }

    @Test
    fun `error clears the flag and keeps captions`() {
        val state = KioskUiState(captions = listOf(entry(1)), isCaptioning = true).withError("BUSY")
        assertFalse(state.isCaptioning)
        assertEquals("BUSY", state.lastError)
        assertEquals(listOf(entry(1)), state.captions)
    }

    @Test
    fun `reducers do not mutate the original state`() {
        val original = KioskUiState()
        original.withCaption(entry(1))
        original.captioningStarted()
        assertEquals(KioskUiState(), original)
    }

    @Test
    fun `household updates replace the household part only`() {
        val household = HouseholdState(householdId = "h1", pairingCode = PairingCode("123456", 1L))
        val state = KioskUiState(captions = listOf(entry(1)), lastError = "boom").withHousehold(household)
        assertEquals(household, state.household)
        assertEquals(listOf(entry(1)), state.captions)
        assertEquals("boom", state.lastError)
    }

    @Test
    fun `upload failure is recorded and a later success clears it`() {
        val failed = KioskUiState().withUploadFailed("PERMISSION_DENIED")
        assertEquals("PERMISSION_DENIED", failed.uploadError)
        assertNull(failed.withUploadSucceeded().uploadError)
    }

    @Test
    fun `an upload failure does not touch the caption error or captions`() {
        val state = KioskUiState(captions = listOf(entry(1)), lastError = "boom").withUploadFailed("x")
        assertEquals("boom", state.lastError)
        assertEquals(listOf(entry(1)), state.captions)
    }

    @Test
    fun `debug status shows the tap hint when all is well`() {
        assertEquals("Debug: tap to caption the next frame | light -", KioskUiState().debugStatus())
    }

    @Test
    fun `debug status lists caption, sync and upload problems`() {
        val state = KioskUiState(
            lastError = "BUSY",
            household = HouseholdState(lastError = "offline"),
            uploadError = "denied"
        )
        assertEquals(
            "Debug: last error - BUSY | light - | sync - offline | upload failed - denied",
            state.debugStatus()
        )
    }

    @Test
    fun `send outcome is recorded for the debug line only`() {
        val state = KioskUiState(captions = listOf(entry(1)))
            .withSendOutcome(CaptureReason.MOTION, SendOutcome.SAME)
        assertEquals("MOTION: SAME (not sent)", state.lastSend)
        assertEquals(listOf(entry(1)), state.captions)
        assertEquals("HEARTBEAT: HEARTBEAT (sent)", state.withSendOutcome(CaptureReason.HEARTBEAT, SendOutcome.HEARTBEAT).lastSend)
    }

    @Test
    fun `debug status shows the last send decision`() {
        val state = KioskUiState().withSendOutcome(CaptureReason.MANUAL, SendOutcome.NEW)
        assertEquals("Debug: tap to caption the next frame | last MANUAL: NEW (sent) | light -", state.debugStatus())
    }

    @Test
    fun `debug status shows the room's light`() {
        val state = KioskUiState().withLight(RoomLightReading(meanLuma = 137, light = RoomLight.BRIGHT))
        assertEquals("Debug: tap to caption the next frame | light 137 (bright)", state.debugStatus())
        assertEquals(
            "Debug: tap to caption the next frame | light 8 (dark)",
            state.withLight(RoomLightReading(meanLuma = 8, light = RoomLight.DARK)).debugStatus()
        )
    }

    @Test
    fun `debug status shows the daily letter after the light, never its text`() {
        val status = LetterStatus(notes = 12, waitingDay = LocalDate.of(2026, 11, 29), waitingSource = CaptionSource.ON_DEVICE)
        assertEquals(
            "Debug: tap to caption the next frame | light - | letter 12 notes, 2026-11-29 waiting (on device) | sync - offline",
            KioskUiState(household = HouseholdState(lastError = "offline")).withLetter(status.debugText()).debugStatus()
        )
        assertEquals(
            "letter 0 notes, 2026-11-28 sent, failed - IllegalStateException: denied",
            LetterStatus(sentDay = LocalDate.of(2026, 11, 28), error = "IllegalStateException: denied").debugText()
        )
    }

    @Test
    fun `debug status shows the debug clock's choice after the letter`() {
        val state = KioskUiState().withLetter("letter 0 notes").withClock("clock 7:05 (-438 min)")
        assertEquals("Debug: tap to caption the next frame | light - | letter 0 notes | clock 7:05 (-438 min)", state.debugStatus())
    }

    @Test
    fun `a sent note is remembered with its time and route only`() {
        val state = KioskUiState().withNoteSent(atMillis = 1_000L, source = CaptionSource.IN_CLOUD)
        assertEquals(SentNote(atMillis = 1_000L, source = CaptionSource.IN_CLOUD), state.lastSent)
    }

    @Test
    fun `a family message replaces the previous one`() {
        val first = KioskMessage(from = "Haruto", text = "We won on Sunday!")
        val second = KioskMessage(from = "Mika", text = "See you on Saturday.")
        val state = KioskUiState().withFamilyMessage(first).withFamilyMessage(second)
        assertEquals(second, state.familyMessage)
        assertNull(KioskUiState().familyMessage)
    }
}
