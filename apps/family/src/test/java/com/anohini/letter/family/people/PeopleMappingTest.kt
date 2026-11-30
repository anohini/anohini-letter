package com.anohini.letter.family.people

import com.anohini.letter.family.pictures.encodePictureBase64
import com.google.firebase.Timestamp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PeopleMappingTest {

    private val face = jpegOf(1, 2)
    private val drawing = jpegOf(3, 4)

    private val person = mapOf<String, Any?>(
        "name" to "Teruko",
        "face" to encodeFaceBase64(face),
        "addedAt" to Timestamp(1_764_366_000L, 0),
        "addedBy" to "kiosk-uid",
        "consent" to true
    )

    private val portrait = mapOf<String, Any?>(
        "image" to encodePictureBase64(drawing),
        "createdAt" to Timestamp(1_764_366_000L, 0),
        "createdBy" to "kiosk-uid",
        "model" to "gemini-2.5-flash-image"
    )

    @Test
    fun `a person with consent is read with their face`() {
        val read = personOrNull("p1", person)
        assertEquals(Person("p1", "Teruko", face, "kiosk-uid", 1_764_366_000_000L), read)
        assertArrayEquals(face, read?.face)
    }

    @Test
    fun `a person just added, without the server time yet, is read too`() {
        assertNull(personOrNull("p1", person + ("addedAt" to null))?.addedAtMillis)
        assertEquals("Teruko", personOrNull("p1", person - "addedAt")?.name)
    }

    @Test
    fun `no consent, no name, no adder or no face is no person`() {
        assertNull(personOrNull("p1", person - "consent"))
        assertNull(personOrNull("p1", person + ("consent" to "true")))
        assertNull(personOrNull("p1", person - "name"))
        assertNull(personOrNull("p1", person + ("name" to "   ")))
        assertNull(personOrNull("p1", person + ("name" to "a".repeat(21))))
        assertNull(personOrNull("p1", person + ("name" to "Ken\nYui")))
        assertNull(personOrNull("p1", person - "addedBy"))
        assertNull(personOrNull("p1", person - "face"))
        assertNull(personOrNull("p1", person + ("face" to "???")))
    }

    @Test
    fun `a stored name is trimmed`() {
        assertEquals("Teruko", personOrNull("p1", person + ("name" to " Teruko "))?.name)
    }

    @Test
    fun `a portrait is read with its model, by the person's id`() {
        assertEquals(Portrait("p1", drawing, "gemini-2.5-flash-image"), portraitOrNull("p1", portrait))
    }

    @Test
    fun `a portrait without a readable image is none, a missing model is unknown`() {
        assertNull(portraitOrNull("p1", portrait - "image"))
        assertNull(portraitOrNull("p1", portrait + ("image" to encodePictureBase64(byteArrayOf(1, 2, 3)))))
        assertEquals("", portraitOrNull("p1", portrait - "model")?.model)
    }

    @Test
    fun `the list is in the order people were added, one just added last`() {
        val pending = personOf("p0", "Sora", addedAt = null)
        val older = personOf("p2", "Yui", addedAt = 1_000L)
        val newer = personOf("p1", "Ken", addedAt = 2_000L)
        val sameTime = personOf("p3", "Mio", addedAt = 2_000L)
        assertEquals(listOf(older, newer, sameTime, pending), listOf(pending, sameTime, newer, older).inAddedOrder())
    }
}
