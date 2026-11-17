package com.anohini.letter.kiosk.faces

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FaceStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private var nextId = 0
    private fun store(dir: File = File(temp.root, "faces")) =
        FaceStore(dir) { "face-${nextId++}.jpg" }

    private val jpeg = byteArrayOf(1, 2, 3)

    @Test
    fun `empty store lists nothing and creates no files`() {
        val dir = File(temp.root, "faces")
        assertEquals(emptyList<FaceEntry>(), store(dir).list())
        assertFalse(dir.exists())
    }

    @Test
    fun `saved face is listed and readable`() {
        val store = store()
        val result = store.save("  Hide ", jpeg) as FaceSaveResult.Saved
        assertEquals("Hide", result.entry.name)
        assertFalse(result.replaced)
        assertEquals(listOf("Hide"), store.list().map { it.name })
        assertArrayEquals(jpeg, store.read(store.list().single()))
    }

    @Test
    fun `faces survive a new store instance on the same directory`() {
        store().save("Hide", jpeg)
        assertEquals(listOf("Hide"), store().list().map { it.name })
    }

    @Test
    fun `invalid name is rejected and nothing is written`() {
        val dir = File(temp.root, "faces")
        assertSame(FaceSaveResult.InvalidName, store(dir).save("Mom!", jpeg))
        assertFalse(dir.exists())
    }

    @Test
    fun `duplicate name replaces the old face and deletes its file`() {
        val dir = File(temp.root, "faces")
        val store = store(dir)
        store.save("Hide", jpeg)
        val result = store.save("hide", byteArrayOf(9)) as FaceSaveResult.Saved
        assertTrue(result.replaced)
        assertEquals(listOf("hide"), store.list().map { it.name })
        assertArrayEquals(byteArrayOf(9), store.read(store.list().single()))
        assertFalse(File(dir, "face-0.jpg").exists())
    }

    @Test
    fun `a fifth face is rejected`() {
        val store = store()
        listOf("A", "B", "C", "D").forEach { store.save(it, jpeg) }
        assertSame(FaceSaveResult.Full, store.save("E", jpeg))
        assertEquals(4, store.list().size)
    }

    @Test
    fun `delete removes the entry and its file`() {
        val dir = File(temp.root, "faces")
        val store = store(dir)
        store.save("Hide", jpeg)
        assertTrue(store.delete("HIDE"))
        assertEquals(emptyList<FaceEntry>(), store.list())
        assertFalse(File(dir, "face-0.jpg").exists())
        assertFalse(store.delete("Hide"))
    }

    @Test
    fun `read of a missing file returns null`() {
        val dir = File(temp.root, "faces")
        val store = store(dir)
        store.save("Hide", jpeg)
        File(dir, "face-0.jpg").delete()
        assertNull(store.read(store.list().single()))
    }

    @Test
    fun `read refuses an entry with an unsafe file name`() {
        assertNull(store().read(FaceEntry("Hide", "../secret.jpg")))
    }
}
