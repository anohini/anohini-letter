package com.anohini.letter.kiosk.household

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionDocumentTest {

    private val entry = CaptionEntry(
        id = "id-1",
        capturedAtMillis = 1_763_270_000_123L,
        text = "Someone seems to be reading on the sofa.",
        source = CaptionSource.ON_DEVICE
    )

    @Test
    fun `map has exactly the four rule-checked fields`() {
        assertEquals(setOf("text", "source", "capturedAt", "createdAt"), entry.toFirestoreMap().keys)
    }

    @Test
    fun `text and source are copied as strings`() {
        val map = entry.toFirestoreMap()
        assertEquals("Someone seems to be reading on the sofa.", map["text"])
        assertEquals("ON_DEVICE", map["source"])
        assertEquals("IN_CLOUD", entry.copy(source = CaptionSource.IN_CLOUD).toFirestoreMap()["source"])
    }

    @Test
    fun `capturedAt keeps millisecond precision`() {
        assertEquals(Timestamp(1_763_270_000L, 123_000_000), entry.toFirestoreMap()["capturedAt"])
    }

    @Test
    fun `createdAt is the server timestamp sentinel`() {
        assertSame(FieldValue.serverTimestamp().javaClass, entry.toFirestoreMap()["createdAt"]!!.javaClass)
    }

    @Test
    fun `the id never becomes a field (it is the document ID)`() {
        assertTrue(entry.toFirestoreMap().values.none { it == "id-1" })
    }

    @Test
    fun `long text is cut to the rule limit`() {
        val text = captionTextForUpload("a".repeat(400))
        assertEquals(MAX_CAPTION_TEXT_CHARS, text.length)
        assertEquals(280, MAX_CAPTION_TEXT_CHARS)
    }

    @Test
    fun `short text is unchanged`() {
        assertEquals("Quiet room.", captionTextForUpload("Quiet room."))
    }

    @Test
    fun `cutting never splits a surrogate pair`() {
        val text = "a".repeat(279) + "😀" // emoji straddles the limit
        val cut = captionTextForUpload(text)
        assertEquals("a".repeat(279), cut)
    }
}
