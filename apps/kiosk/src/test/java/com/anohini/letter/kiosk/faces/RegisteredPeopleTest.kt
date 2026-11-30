package com.anohini.letter.kiosk.faces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The People panel's list follows the store: add, replace (same name, any case) and remove. */
class RegisteredPeopleTest {

    @get:Rule
    val temp = TemporaryFolder()

    private var nextId = 0
    private val store by lazy { FaceStore(File(temp.root, "faces")) { "face-${nextId++}.jpg" } }
    private val jpeg = byteArrayOf(1, 2, 3)

    private fun people() = RegisteredPeople.of(store.list())

    @Test
    fun `nobody is registered at first`() {
        val people = people()
        assertTrue(people.isEmpty)
        assertFalse(people.isFull)
        assertEquals(emptyList<String>(), people.names)
    }

    @Test
    fun `an added person goes last, with their own face`() {
        store.save("Hide", jpeg)
        store.save("Mom", jpeg)
        assertEquals(
            listOf(RegisteredPerson("Hide", "face-0.jpg"), RegisteredPerson("Mom", "face-1.jpg")),
            people().people
        )
    }

    @Test
    fun `adding the same name again replaces the face in place, with a new face key`() {
        store.save("Hide", jpeg)
        store.save("Mom", jpeg)
        val before = people().people.first()
        store.save("hide", byteArrayOf(9))
        val after = people()
        assertEquals(listOf("hide", "Mom"), after.names)
        // A new key, so the panel shows the new crop instead of the cached old one.
        assertNotEquals(before.faceKey, after.people.first().faceKey)
    }

    @Test
    fun `a removed person leaves the others in order`() {
        listOf("Hide", "Mom", "Kanata").forEach { store.save(it, jpeg) }
        store.delete("mom")
        assertEquals(listOf("Hide", "Kanata"), people().names)
    }

    @Test
    fun `the list is full at the collage's limit`() {
        listOf("A", "B", "C").forEach { store.save(it, jpeg) }
        assertFalse(people().isFull)
        store.save("D", jpeg)
        assertTrue(people().isFull)
        assertEquals(MAX_FACES, people().people.size)
    }

    @Test
    fun `a person is found by name in any case`() {
        store.save("Hide", jpeg)
        assertEquals("Hide", people().find("HIDE")?.name)
        assertEquals(null, people().find("Mom"))
    }

    @Test
    fun `nobody is in Ano's pictures at first`() {
        store.save("Hide", jpeg)
        assertNull(people().inPictures)
        assertFalse(people().isInPictures("Hide"))
    }

    @Test
    fun `the person in Ano's pictures is shown by their registered name`() {
        store.save("Hide", jpeg)
        store.save("Mom", jpeg)
        val shown = people().withInPictures("HIDE")
        assertEquals("Hide", shown.inPictures)
        assertTrue(shown.isInPictures("hide"))
        assertFalse(shown.isInPictures("Mom"))
        assertEquals(people().people, shown.people)
    }

    @Test
    fun `someone not registered is never shown in Ano's pictures`() {
        store.save("Hide", jpeg)
        assertNull(people().withInPictures("Mom").inPictures)
        assertNull(people().withInPictures(null).inPictures)
    }
}
