package com.anohini.letter.kiosk.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SlideshowTest {

    @Test
    fun `next photo advances and wraps`() {
        val ids = listOf("a", "b", "c")
        assertEquals("b", nextPhotoId(ids, "a"))
        assertEquals("a", nextPhotoId(ids, "c"))
    }

    @Test
    fun `next photo starts from the newest when the current one is unknown`() {
        assertEquals("a", nextPhotoId(listOf("a", "b"), null))
        assertEquals("a", nextPhotoId(listOf("a", "b"), "gone"))
    }

    @Test
    fun `next photo of an empty list is null`() {
        assertNull(nextPhotoId(emptyList(), "a"))
    }

    @Test
    fun `a single photo stays`() {
        assertEquals("a", nextPhotoId(listOf("a"), "a"))
    }

    @Test
    fun `the first list shows the newest photo`() {
        assertEquals("a", photoAfterListChange(emptyList(), listOf("a", "b"), null))
    }

    @Test
    fun `a newly arrived photo is shown right away`() {
        assertEquals("new", photoAfterListChange(listOf("a", "b"), listOf("new", "a", "b"), "b"))
    }

    @Test
    fun `the current photo is kept when the list changes otherwise`() {
        assertEquals("b", photoAfterListChange(listOf("a", "b", "c"), listOf("a", "b"), "b"))
    }

    @Test
    fun `a removed current photo falls back to the newest`() {
        assertEquals("a", photoAfterListChange(listOf("a", "b"), listOf("a"), "b"))
    }

    @Test
    fun `an emptied list shows nothing`() {
        assertNull(photoAfterListChange(listOf("a"), emptyList(), "a"))
    }
}
