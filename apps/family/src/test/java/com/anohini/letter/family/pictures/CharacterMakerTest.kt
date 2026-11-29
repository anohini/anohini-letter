package com.anohini.letter.family.pictures

import com.anohini.letter.family.household.RemoteErrorKind
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterMakerTest {

    private val jpeg = byteArrayOf(-1, -40, 1)

    @Test
    fun `opening asks for consent first, unticked`() {
        assertEquals(CharacterMaker.Asking(agreed = false), CharacterMaker.Idle().opened())
    }

    @Test
    fun `a photo can only be picked once consent is ticked`() {
        val asking = CharacterMaker.Idle().opened()
        assertFalse(asking.canPick)
        assertSame(asking, asking.photoPicked())
        val agreed = asking.agreed(true)
        assertTrue(agreed.canPick)
        assertEquals(CharacterMaker.Drawing, agreed.photoPicked())
        assertFalse(agreed.agreed(false).canPick)
    }

    @Test
    fun `ticking clears an earlier message`() {
        assertEquals(CharacterMaker.Asking(agreed = true), CharacterMaker.Asking(agreed = true, message = "x").agreed(true))
    }

    @Test
    fun `a drawn character is proposed`() {
        val proposed = CharacterMaker.Drawing.drawn(CharacterDrawOutcome.Drawn(jpeg))
        assertTrue(proposed is CharacterMaker.Proposed)
        assertArrayEquals(jpeg, (proposed as CharacterMaker.Proposed).jpeg)
        assertTrue(proposed.canPick)
    }

    @Test
    fun `a failed drawing goes back to picking, consent kept, with a calm line`() {
        assertEquals(
            CharacterMaker.Asking(agreed = true, message = CHARACTER_NO_IMAGE_TEXT),
            CharacterMaker.Drawing.drawn(CharacterDrawOutcome.NoImage)
        )
        assertEquals(
            CharacterMaker.Asking(agreed = true, message = CHARACTER_PHOTO_UNREADABLE_TEXT),
            CharacterMaker.Drawing.drawn(CharacterDrawOutcome.Unreadable)
        )
        assertEquals(
            CharacterMaker.Asking(agreed = true, message = PICTURE_NETWORK_TEXT),
            CharacterMaker.Drawing.drawn(CharacterDrawOutcome.Failed(RemoteErrorKind.NETWORK))
        )
        assertEquals(
            CharacterMaker.Asking(agreed = true, message = CHARACTER_DRAW_FAILED_TEXT),
            CharacterMaker.Drawing.drawn(CharacterDrawOutcome.Failed(RemoteErrorKind.OTHER))
        )
    }

    @Test
    fun `a drawing that ends after cancel changes nothing`() {
        val idle = CharacterMaker.Idle()
        assertSame(idle, idle.drawn(CharacterDrawOutcome.Drawn(jpeg)))
    }

    @Test
    fun `try again picks another photo from the proposal`() {
        assertEquals(CharacterMaker.Drawing, CharacterMaker.Proposed(jpeg).photoPicked())
    }

    @Test
    fun `use saves the proposal, and saving ends the maker`() {
        val saving = CharacterMaker.Proposed(jpeg).using()
        assertTrue(saving is CharacterMaker.Saving)
        assertEquals(CharacterMaker.Idle(), saving.saved(CharacterSaveOutcome.Saved))
    }

    @Test
    fun `a failed save keeps the proposal with a line`() {
        val back = CharacterMaker.Saving(jpeg).saved(CharacterSaveOutcome.Failed(RemoteErrorKind.DENIED))
        assertEquals(CharacterMaker.Proposed(jpeg, CHARACTER_SAVE_FAILED_TEXT), back)
        assertEquals(
            CharacterMaker.Proposed(jpeg, PICTURE_NETWORK_TEXT),
            CharacterMaker.Saving(jpeg).saved(CharacterSaveOutcome.Failed(RemoteErrorKind.NETWORK))
        )
    }

    @Test
    fun `use only works on a proposal`() {
        val asking = CharacterMaker.Asking(agreed = true)
        assertSame(asking, asking.using())
    }

    @Test
    fun `cancel always closes the maker`() {
        listOf(
            CharacterMaker.Asking(agreed = true),
            CharacterMaker.Drawing,
            CharacterMaker.Proposed(jpeg),
            CharacterMaker.Saving(jpeg)
        ).forEach { assertEquals(CharacterMaker.Idle(), it.cancelled()) }
    }

    @Test
    fun `the maker is open in every step but idle`() {
        assertFalse(CharacterMaker.Idle().isOpen)
        assertTrue(CharacterMaker.Asking().isOpen)
        assertTrue(CharacterMaker.Drawing.isOpen)
        assertTrue(CharacterMaker.Saving(jpeg).isOpen)
    }
}
