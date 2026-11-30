package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.faces.FaceStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FilePictureMarkStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val dir by lazy { File(temp.root, "faces") }
    private val store by lazy { FilePictureMarkStore(dir) }

    @Test
    fun `there is no mark at first, and no file is made for it`() {
        assertNull(store.load())
        assertFalse(dir.exists())
    }

    @Test
    fun `a saved mark is read back, also by a new store`() {
        store.save(PictureMark("Hide"))
        assertEquals(PictureMark("Hide"), store.load())
        assertEquals(PictureMark("Hide"), FilePictureMarkStore(dir).load())
    }

    @Test
    fun `a new mark replaces the old one`() {
        store.save(PictureMark("Hide"))
        store.save(PictureMark("Mom"))
        assertEquals(PictureMark("Mom"), store.load())
        store.save(PictureMark("Mom", withdrawn = true))
        assertEquals(PictureMark("Mom", withdrawn = true), store.load())
    }

    @Test
    fun `clearing removes the mark and its file`() {
        store.save(PictureMark("Hide"))
        store.clear()
        assertNull(store.load())
        assertEquals(emptyList<String>(), dir.list().orEmpty().toList())
    }

    @Test
    fun `clearing with no mark is fine`() {
        store.clear()
        assertNull(store.load())
    }

    @Test
    fun `a tampered file reads as no mark`() {
        dir.mkdirs()
        File(dir, PICTURE_MARK_FILE).writeText("in\tH1de")
        assertNull(store.load())
    }

    @Test
    fun `the mark sits next to the face index without disturbing the faces`() {
        val faces = FaceStore(dir) { "face-1.jpg" }
        faces.save("Hide", byteArrayOf(1, 2, 3))
        store.save(PictureMark("Hide"))
        assertEquals(listOf("Hide"), faces.list().map { it.name })
        assertTrue(File(dir, PICTURE_MARK_FILE).isFile)
        store.clear()
        assertEquals(listOf("Hide"), faces.list().map { it.name })
    }
}
