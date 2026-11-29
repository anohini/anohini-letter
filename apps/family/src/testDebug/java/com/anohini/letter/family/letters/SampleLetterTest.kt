package com.anohini.letter.family.letters

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.TEST_NOW
import com.anohini.letter.family.TEST_ZONE
import com.anohini.letter.family.today.morningUpAt
import com.anohini.letter.family.today.wakeUpLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Debug builds only (src/testDebug): release builds have no sample letter at all. */
class SampleLetterTest {

    private val sample = sampleLetter(TEST_NOW, TEST_ZONE)

    @Test
    fun `the sample is yesterday's letter, written on the device`() {
        assertNotNull(sample)
        assertEquals(LocalDate.of(2026, 11, 17), sample?.day)
        assertEquals(CaptionSource.ON_DEVICE, sample?.source)
        assertTrue(sample?.text.orEmpty().isNotBlank())
    }

    @Test
    fun `with the sample, the screen shows she was up at 6 40 this morning`() {
        val upAt = morningUpAt(listOfNotNull(sample), TEST_NOW, TEST_ZONE)
        assertEquals("6:40", upAt?.let { wakeUpLabel(it, TEST_ZONE) })
    }
}
