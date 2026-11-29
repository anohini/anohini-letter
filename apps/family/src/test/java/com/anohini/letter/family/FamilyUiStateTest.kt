package com.anohini.letter.family

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.session.PairingFailure
import com.anohini.letter.family.session.StartDestination
import com.anohini.letter.family.session.pairingMessage
import com.anohini.letter.family.session.timelineErrorMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FamilyUiStateTest {

    private val entry = CaptionEntry("c1", 1L, "Quiet room.", CaptionSource.ON_DEVICE)

    @Test
    fun `start destinations map to screens`() {
        assertEquals(FamilyUiState.Pairing(), StartDestination.Pairing.toUiState())
        assertEquals(FamilyUiState.Timeline("h1"), StartDestination.Timeline("h1").toUiState())
    }

    @Test
    fun `input is sanitized and clears the previous message`() {
        val state = FamilyUiState.Pairing(message = "old").withInput("12 3a456789")
        assertEquals("123456", state.codeInput)
        assertNull(state.message)
    }

    @Test
    fun `submit is allowed only for a complete code while idle`() {
        assertFalse(FamilyUiState.Pairing(codeInput = "12345").canSubmit)
        assertTrue(FamilyUiState.Pairing(codeInput = "123456").canSubmit)
        assertFalse(FamilyUiState.Pairing(codeInput = "123456").submitting().canSubmit)
    }

    @Test
    fun `submitting sets working and clears the message`() {
        val state = FamilyUiState.Pairing(codeInput = "123456", message = "old").submitting()
        assertTrue(state.isWorking)
        assertNull(state.message)
    }

    @Test
    fun `failure stops working and shows the friendly message, keeping the input`() {
        val state = FamilyUiState.Pairing(codeInput = "123456").submitting().failed(PairingFailure.INVALID_CODE)
        assertFalse(state.isWorking)
        assertEquals(pairingMessage(PairingFailure.INVALID_CODE), state.message)
        assertEquals("123456", state.codeInput)
    }

    @Test
    fun `timeline starts loading and captions end loading and clear errors`() {
        val initial = FamilyUiState.Timeline("h1")
        assertTrue(initial.isLoading)
        val failed = initial.withError(RemoteErrorKind.NETWORK)
        assertFalse(failed.isLoading)
        assertEquals(timelineErrorMessage(RemoteErrorKind.NETWORK), failed.errorMessage)
        val loaded = failed.withCaptions(listOf(entry))
        assertEquals(listOf(entry), loaded.captions)
        assertNull(loaded.errorMessage)
        assertFalse(loaded.isLoading)
    }

    @Test
    fun `an error keeps the captions already shown`() {
        val state = FamilyUiState.Timeline("h1").withCaptions(listOf(entry)).withError(RemoteErrorKind.DENIED)
        assertEquals(listOf(entry), state.captions)
    }

    @Test
    fun `empty state shows only after loading with no captions`() {
        assertFalse(FamilyUiState.Timeline("h1").isEmpty)
        assertTrue(FamilyUiState.Timeline("h1").withCaptions(emptyList()).isEmpty)
        assertFalse(FamilyUiState.Timeline("h1").withCaptions(listOf(entry)).isEmpty)
    }

    @Test
    fun `letters arrive once loaded, and a failed listener keeps those shown`() {
        val letter = DailyLetter("2026-11-17", LocalDate.of(2026, 11, 17), "A calm day.", CaptionSource.ON_DEVICE)
        val initial = FamilyUiState.Timeline("h1")
        assertFalse(initial.lettersLoaded)
        val loaded = initial.withLetters(listOf(letter))
        assertTrue(loaded.lettersLoaded)
        assertEquals(listOf(letter), loaded.letters)
        val failed = loaded.lettersUnavailable()
        assertTrue(failed.lettersLoaded)
        assertEquals(listOf(letter), failed.letters)
        assertTrue(initial.lettersUnavailable().lettersLoaded)
    }
}
