package com.anohini.letter.family.photos

import com.anohini.letter.family.household.PhotoFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoNoteTest {

    @Test
    fun `the message keeps at most 80 characters and the name at most 20`() {
        val draft = PhotoNoteDraft().withMessage("a".repeat(100)).withName("b".repeat(30))
        assertEquals("a".repeat(PHOTO_NOTE_MAX_CHARS), draft.message)
        assertEquals("b".repeat(SENDER_NAME_MAX_CHARS), draft.name)
    }

    @Test
    fun `pasted line breaks become spaces, so the message stays one line`() {
        assertEquals("We won on Sunday!", PhotoNoteDraft().withMessage("We won\non\r\nSunday!").message)
        assertEquals("Haru to", PhotoNoteDraft().withName("Haru\nto").name)
    }

    @Test
    fun `the limit never cuts an emoji in half`() {
        val text = "a".repeat(PHOTO_NOTE_MAX_CHARS - 1) + "🎉"
        assertEquals("a".repeat(PHOTO_NOTE_MAX_CHARS - 1), limitOneLine(text, PHOTO_NOTE_MAX_CHARS))
        assertEquals("🎉", limitOneLine("🎉", 2))
    }

    @Test
    fun `a blank message writes nothing, even with a name`() {
        assertNull(PhotoNoteDraft(message = "   ", name = "Haruto").toPhotoNote())
        assertNull(PhotoNoteDraft().toPhotoNote())
    }

    @Test
    fun `both are trimmed, and a blank name leaves only the note`() {
        assertEquals(PhotoNote("We won on Sunday!", from = "Haruto"), PhotoNoteDraft("  We won on Sunday! ", " Haruto ").toPhotoNote())
        assertEquals(PhotoNote("We won on Sunday!", from = null), PhotoNoteDraft("We won on Sunday!", "  ").toPhotoNote())
    }

    @Test
    fun `the document gets note and from only when there are words`() {
        assertEquals(emptyMap<String, String>(), photoNoteFields(null))
        assertEquals(mapOf(PhotoFields.NOTE to "Hi"), photoNoteFields(PhotoNote("Hi", from = null)))
        assertEquals(
            mapOf(PhotoFields.NOTE to "Hi", PhotoFields.FROM to "Haruto"),
            photoNoteFields(PhotoNote("Hi", from = "Haruto"))
        )
    }

    @Test
    fun `the counter shows the characters used of the limit`() {
        assertEquals("17 / 80", photoNoteCounter("We won on Sunday!"))
        assertEquals("0 / 80", photoNoteCounter(""))
    }

    @Test
    fun `text read back or remembered is trimmed, and blank is none`() {
        assertEquals("Haruto", trimmedOrNull(" Haruto "))
        assertNull(trimmedOrNull("  "))
        assertNull(trimmedOrNull(null))
    }
}
