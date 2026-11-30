package com.anohini.letter.family.letters

import com.anohini.letter.core.CaptionSource
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Date

class LetterMappingTest {

    private val valid = mapOf<String, Any?>(
        "text" to "  She came back from the field around ten.  ",
        "day" to "2026-11-28",
        "writtenAt" to Timestamp(1_764_330_000L, 0),
        "sentAt" to Timestamp(1_764_366_060L, 500_000_000),
        "upAt" to Timestamp(1_764_366_000L, 0),
        "source" to "ON_DEVICE"
    )

    @Test
    fun `a full document becomes a letter`() {
        assertEquals(
            DailyLetter(
                id = "2026-11-28",
                day = LocalDate.of(2026, 11, 28),
                text = "She came back from the field around ten.",
                source = CaptionSource.ON_DEVICE,
                writtenAtMillis = 1_764_330_000_000L,
                sentAtMillis = 1_764_366_060_500L,
                upAtMillis = 1_764_366_000_000L
            ),
            letterOrNull("2026-11-28", valid)
        )
    }

    @Test
    fun `missing or malformed day falls back to the document id`() {
        assertEquals(LocalDate.of(2026, 11, 27), letterOrNull("2026-11-27", valid - "day")?.day)
        assertEquals(LocalDate.of(2026, 11, 27), letterOrNull("2026-11-27", valid + ("day" to "28 Nov"))?.day)
        assertEquals(LocalDate.of(2026, 11, 27), letterOrNull("2026-11-27", valid + ("day" to 20261128L))?.day)
    }

    @Test
    fun `a letter without any day is skipped`() {
        assertNull(letterOrNull("latest", valid - "day"))
    }

    @Test
    fun `missing or blank text is skipped`() {
        assertNull(letterOrNull("2026-11-28", valid - "text"))
        assertNull(letterOrNull("2026-11-28", valid + ("text" to "  ")))
        assertNull(letterOrNull("2026-11-28", valid + ("text" to 3L)))
    }

    @Test
    fun `missing or wrongly typed times are left out, dates are read too`() {
        val letter = letterOrNull("2026-11-28", valid - "writtenAt" + ("sentAt" to "06:41") + ("upAt" to Date(1_764_366_000_123L)))
        assertNull(letter?.writtenAtMillis)
        assertNull(letter?.sentAtMillis)
        assertEquals(1_764_366_000_123L, letter?.upAtMillis)
    }

    @Test
    fun `a letter carries its checked scene, if any`() {
        val scene = mapOf("place" to "sofa", "activity" to "resting with tea", "objects" to listOf("cup"), "timeOfDay" to "afternoon")
        assertEquals(
            LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON),
            letterOrNull("2026-11-28", valid + ("scene" to scene))?.scene
        )
        assertNull(letterOrNull("2026-11-28", valid)?.scene)
        assertNull(letterOrNull("2026-11-28", valid + ("scene" to null))?.scene)
        assertNull(letterOrNull("2026-11-28", valid + ("scene" to scene + ("place" to "bathroom")))?.scene)
    }

    @Test
    fun `a letter's scene carries the people it names`() {
        val scene = mapOf(
            "place" to "veranda",
            "activity" to "watering the plants",
            "objects" to listOf("watering can"),
            "timeOfDay" to "morning",
            "people" to listOf("Teruko")
        )
        assertEquals(
            LetterScene("veranda", "watering the plants", listOf("watering can"), TimeOfDay.MORNING, listOf("Teruko")),
            letterOrNull("2026-11-28", valid + ("scene" to scene))?.scene
        )
    }

    @Test
    fun `a broken scene never hides the letter`() {
        val letter = letterOrNull("2026-11-28", valid + ("scene" to "sofa"))
        assertEquals("She came back from the field around ten.", letter?.text)
        assertNull(letter?.scene)
    }

    @Test
    fun `only an explicit on-device letter is shown as on-device`() {
        assertEquals(CaptionSource.IN_CLOUD, letterOrNull("2026-11-28", valid + ("source" to "IN_CLOUD"))?.source)
        assertEquals(CaptionSource.IN_CLOUD, letterOrNull("2026-11-28", valid - "source")?.source)
        assertEquals(CaptionSource.IN_CLOUD, letterOrNull("2026-11-28", valid + ("source" to "on_device"))?.source)
    }
}
