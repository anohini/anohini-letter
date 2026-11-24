package com.anohini.letter.kiosk.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePhotoTest {

    @Test
    fun `a photo's words are read trimmed`() {
        assertEquals("We won on Sunday!", photoText("  We won on Sunday! "))
    }

    @Test
    fun `missing, blank or non-text words are none`() {
        assertNull(photoText(null))
        assertNull(photoText("   "))
        assertNull(photoText(42L))
        assertNull(photoText(listOf("We", "won")))
    }

    @Test
    fun `a photo has no words unless the family wrote some`() {
        val photo = HomePhoto(id = "p1", jpeg = ByteArray(1), width = 4, height = 3, addedAtMillis = 0L)
        assertNull(photo.note)
        assertNull(photo.from)
    }
}
