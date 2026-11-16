package com.anohini.letter.kiosk.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptionTextTest {

    @Test
    fun `null input is rejected`() {
        assertNull(cleanCaption(null))
    }

    @Test
    fun `empty and blank input is rejected`() {
        assertNull(cleanCaption(""))
        assertNull(cleanCaption("   \n\t  "))
    }

    @Test
    fun `surrounding whitespace is trimmed`() {
        assertEquals(
            "Someone seems to be reading.",
            cleanCaption("  Someone seems to be reading.  \n")
        )
    }

    @Test
    fun `inner whitespace and newlines collapse to single spaces`() {
        assertEquals(
            "Someone seems to be making tea.",
            cleanCaption("Someone   seems\nto be\t\tmaking tea.")
        )
    }

    @Test
    fun `only the first sentence is kept`() {
        assertEquals(
            "Someone seems to be watering plants.",
            cleanCaption("Someone seems to be watering plants. The room looks bright! Is it morning?")
        )
    }

    @Test
    fun `question and exclamation marks end a sentence`() {
        assertEquals("Someone seems to be waving!", cleanCaption("Someone seems to be waving! Hello."))
    }

    @Test
    fun `text without terminal punctuation is kept whole`() {
        assertEquals(
            "Someone seems to be sitting on the sofa",
            cleanCaption("Someone seems to be sitting on the sofa")
        )
    }

    @Test
    fun `a decimal point does not split the sentence`() {
        assertEquals(
            "Someone seems to be holding a 1.5 liter bottle.",
            cleanCaption("Someone seems to be holding a 1.5 liter bottle. Next.")
        )
    }

    @Test
    fun `punctuation only is rejected`() {
        assertNull(cleanCaption(" . "))
    }
}
