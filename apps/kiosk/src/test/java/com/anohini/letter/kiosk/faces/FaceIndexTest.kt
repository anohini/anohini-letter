package com.anohini.letter.kiosk.faces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceIndexTest {

    private fun entry(name: String, id: String = name.lowercase()) = FaceEntry(name, "face-$id.jpg")

    @Test
    fun `put adds a new face at the end`() {
        val result = FaceIndex(listOf(entry("Hide"))).put(entry("Kanata"))
        result as FacePut.Added
        assertEquals(listOf("Hide", "Kanata"), result.index.names)
        assertNull(result.replaced)
    }

    @Test
    fun `put with an existing name replaces the old face in place`() {
        val old = entry("Hide", "old")
        val index = FaceIndex(listOf(old, entry("Kanata")))
        val result = index.put(entry("hide", "new")) as FacePut.Added
        assertEquals(listOf("hide", "Kanata"), result.index.names)
        assertEquals("face-new.jpg", result.index.entries[0].fileName)
        assertEquals(old, result.replaced)
        // The original index is not modified.
        assertEquals(listOf("Hide", "Kanata"), index.names)
    }

    @Test
    fun `a fifth face is rejected but a replacement is still allowed when full`() {
        val full = FaceIndex(listOf(entry("A"), entry("B"), entry("C"), entry("D")))
        assertSame(FacePut.Full, full.put(entry("E")))
        assertTrue(full.put(entry("b", "new")) is FacePut.Added)
    }

    @Test
    fun `remove drops the face by name`() {
        val index = FaceIndex(listOf(entry("Hide"), entry("Kanata")))
        val (after, removed) = index.remove("KANATA")
        assertEquals(listOf("Hide"), after.names)
        assertEquals(entry("Kanata"), removed)
    }

    @Test
    fun `remove of an unknown name changes nothing`() {
        val index = FaceIndex(listOf(entry("Hide")))
        val (after, removed) = index.remove("Kanata")
        assertEquals(index, after)
        assertNull(removed)
    }

    @Test
    fun `serialisation round-trips`() {
        val index = FaceIndex(listOf(entry("Hide"), entry("Mary-Jane O'Neil", "mj"), entry("かなた", "k")))
        assertEquals(index, FaceIndex.parse(index.serialize()))
    }

    @Test
    fun `parse skips malformed lines invalid names and unsafe file names`() {
        val text = listOf(
            "face-a.jpg\tHide",
            "garbage",
            "face-b.jpg\tBad1",
            "../../etc/passwd\tKanata",
            "face-c.png\tKanata",
            "",
            "face-d.jpg\tKanata"
        ).joinToString("\n")
        assertEquals(listOf("Hide", "Kanata"), FaceIndex.parse(text).names)
    }

    @Test
    fun `parse keeps the first of duplicate names and at most four faces`() {
        val text = listOf("A", "a", "B", "C", "D", "E").mapIndexed { i, n -> "face-$i.jpg\t$n" }.joinToString("\n")
        assertEquals(listOf("A", "B", "C", "D"), FaceIndex.parse(text).names)
    }

    @Test
    fun `safe file names follow the generated pattern only`() {
        assertTrue(isSafeFaceFileName("face-0f8e7c1a-1234-4abc-9def-001122334455.jpg"))
        listOf("face-.jpg", "face-a/b.jpg", "../face-a.jpg", "face-a.jpeg", "hide.jpg").forEach {
            assertTrue("expected '$it' to be unsafe", !isSafeFaceFileName(it))
        }
    }
}
