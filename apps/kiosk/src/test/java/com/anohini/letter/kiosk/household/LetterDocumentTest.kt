package com.anohini.letter.kiosk.household

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.letter.DailyLetter
import com.anohini.letter.kiosk.letter.LetterScene
import com.anohini.letter.kiosk.letter.TimeOfDay
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LetterDocumentTest {

    private val letter = DailyLetter(
        day = LocalDate.of(2026, 11, 29),
        text = "Someone seemed to make tea in the morning. The cat came to the veranda again.",
        source = CaptionSource.ON_DEVICE,
        writtenAtMillis = 1_764_420_000_250L,
        upAtMillis = 1_764_452_400_000L
    )

    @Test
    fun `the document id is the letter's day`() {
        assertEquals("2026-11-29", letter.documentId())
    }

    @Test
    fun `map has exactly the seven rule-checked fields`() {
        assertEquals(setOf("text", "day", "writtenAt", "sentAt", "upAt", "source", "scene"), letter.toFirestoreMap().keys)
    }

    @Test
    fun `values are written as the rules expect`() {
        val map = letter.toFirestoreMap()
        assertEquals(letter.text, map["text"])
        assertEquals("2026-11-29", map["day"])
        assertEquals(Timestamp(1_764_420_000L, 250_000_000), map["writtenAt"])
        assertSame(FieldValue.serverTimestamp().javaClass, map["sentAt"]!!.javaClass)
        assertEquals(Timestamp(1_764_452_400L, 0), map["upAt"])
        assertEquals("ON_DEVICE", map["source"])
    }

    @Test
    fun `no morning seen is a null up time, still present`() {
        val map = letter.copy(upAtMillis = null, source = CaptionSource.IN_CLOUD).toFirestoreMap()
        assertTrue(map.containsKey("upAt"))
        assertNull(map["upAt"])
        assertEquals("IN_CLOUD", map["source"])
    }

    @Test
    fun `a long text is cut to the rule limit`() {
        val map = letter.copy(text = "x".repeat(1500)).toFirestoreMap()
        assertEquals(MAX_LETTER_TEXT_CHARS, (map["text"] as String).length)
    }

    @Test
    fun `a letter without a scene has a null scene, still present`() {
        val map = letter.toFirestoreMap()
        assertTrue(map.containsKey("scene"))
        assertNull(map["scene"])
    }

    @Test
    fun `the scene is a map of exactly its four fields`() {
        val scene = LetterScene("sofa", "resting with tea", listOf("cup", "cushion"), TimeOfDay.AFTERNOON)
        assertEquals(
            mapOf(
                "place" to "sofa",
                "activity" to "resting with tea",
                "objects" to listOf("cup", "cushion"),
                "timeOfDay" to "afternoon"
            ),
            letter.copy(scene = scene).toFirestoreMap()["scene"]
        )
    }

    @Test
    fun `the scene's people are sent as a list when it names someone`() {
        val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON, people = listOf("Teruko", "Hana"))
        val sent = letter.copy(scene = scene).toFirestoreMap()["scene"] as Map<*, *>
        assertEquals(listOf("Teruko", "Hana"), sent["people"])
        assertEquals(setOf("place", "activity", "objects", "timeOfDay", "people"), sent.keys)
    }

    @Test
    fun `a scene naming nobody leaves the people key out`() {
        val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON)
        val sent = letter.copy(scene = scene).toFirestoreMap()["scene"] as Map<*, *>
        assertEquals(setOf("place", "activity", "objects", "timeOfDay"), sent.keys)
    }

    @Test
    fun `a scene with too many or too long names is sent as none`() {
        val scene = LetterScene("sofa", "resting with tea", emptyList(), TimeOfDay.NIGHT, people = listOf("A", "B", "C", "D"))
        assertNull(letter.copy(scene = scene).toFirestoreMap()["scene"])
        assertNull(letter.copy(scene = scene.copy(people = listOf("x".repeat(21)))).toFirestoreMap()["scene"])
    }

    @Test
    fun `a scene over the rule limits is sent as none`() {
        val scene = LetterScene("sofa", "resting with tea", listOf("a", "b", "c", "d"), TimeOfDay.NIGHT)
        assertNull(letter.copy(scene = scene).toFirestoreMap()["scene"])
        assertNull(letter.copy(scene = scene.copy(objects = emptyList(), place = "x".repeat(41))).toFirestoreMap()["scene"])
    }
}
