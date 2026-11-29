package com.anohini.letter.family.pictures

import com.google.firebase.Timestamp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PictureMappingTest {

    private val jpeg = byteArrayOf(-1, -40, -1, -32, 0, 16)
    private val image = encodePictureBase64(jpeg)

    private val character = mapOf<String, Any?>(
        "image" to image,
        "createdAt" to Timestamp(1_764_366_000L, 0),
        "createdBy" to "uid-1",
        "consent" to true
    )

    private val illustration = mapOf<String, Any?>(
        "image" to image,
        "day" to "2026-11-28",
        "createdAt" to Timestamp(1_764_366_000L, 0),
        "createdBy" to "uid-1",
        "source" to "IN_CLOUD",
        "model" to "gemini-2.5-flash-image"
    )

    @Test
    fun `a character with consent is read`() {
        assertArrayEquals(jpeg, characterOrNull(character)?.jpeg)
    }

    @Test
    fun `a pending character without its server time is read too`() {
        assertArrayEquals(jpeg, characterOrNull(character + ("createdAt" to null))?.jpeg)
    }

    @Test
    fun `no consent or no image is no character`() {
        assertNull(characterOrNull(character - "consent"))
        assertNull(characterOrNull(character + ("consent" to false)))
        assertNull(characterOrNull(character + ("consent" to "true")))
        assertNull(characterOrNull(character - "image"))
        assertNull(characterOrNull(character + ("image" to "???")))
    }

    @Test
    fun `an illustration is read with its day and model`() {
        val read = illustrationOrNull("2026-11-28", illustration)
        assertEquals(LocalDate.of(2026, 11, 28), read?.day)
        assertEquals("gemini-2.5-flash-image", read?.model)
        assertArrayEquals(jpeg, read?.jpeg)
    }

    @Test
    fun `the day must match the document id`() {
        assertNull(illustrationOrNull("2026-11-27", illustration))
        assertNull(illustrationOrNull("latest", illustration + ("day" to "latest")))
        assertNull(illustrationOrNull("2026-11-28", illustration - "day"))
    }

    @Test
    fun `only a cloud picture with an image is shown`() {
        assertNull(illustrationOrNull("2026-11-28", illustration + ("source" to "ON_DEVICE")))
        assertNull(illustrationOrNull("2026-11-28", illustration - "image"))
    }

    @Test
    fun `a missing model name is shown as unknown`() {
        assertEquals("", illustrationOrNull("2026-11-28", illustration - "model")?.model)
    }

    @Test
    fun `pictures compare by their bytes`() {
        assertEquals(CharacterImage(jpeg.copyOf()), CharacterImage(jpeg))
        assertEquals(
            Illustration(LocalDate.of(2026, 11, 28), jpeg.copyOf(), "m"),
            Illustration(LocalDate.of(2026, 11, 28), jpeg, "m")
        )
    }
}
