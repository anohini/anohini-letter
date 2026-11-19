package com.anohini.letter.kiosk.room

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueEditTest {

    @Test
    fun `a lone current item gets the next appended`() {
        assertEquals(QueueEdit(dropPlayed = 0, next = NextEdit.APPEND, dropExtra = 0), queueEdit(listOf("a"), 0, "b"))
    }

    @Test
    fun `a matching queued item is kept`() {
        assertEquals(QueueEdit(dropPlayed = 0, next = NextEdit.KEEP, dropExtra = 0), queueEdit(listOf("a", "b"), 0, "b"))
    }

    @Test
    fun `a different queued item is replaced`() {
        assertEquals(QueueEdit(dropPlayed = 0, next = NextEdit.REPLACE, dropExtra = 0), queueEdit(listOf("a", "b"), 0, "c"))
    }

    @Test
    fun `played items are dropped and the next appended`() {
        assertEquals(QueueEdit(dropPlayed = 1, next = NextEdit.APPEND, dropExtra = 0), queueEdit(listOf("a", "b"), 1, "c"))
    }

    @Test
    fun `items beyond the next are dropped`() {
        assertEquals(QueueEdit(dropPlayed = 1, next = NextEdit.KEEP, dropExtra = 2), queueEdit(listOf("x", "a", "b", "c", "d"), 1, "b"))
    }

    @Test
    fun `a hold queued after itself is kept`() {
        assertEquals(QueueEdit(dropPlayed = 0, next = NextEdit.KEEP, dropExtra = 0), queueEdit(listOf("idle", "idle"), 0, "idle"))
    }

    @Test
    fun `with nothing next every queued item is dropped`() {
        assertEquals(QueueEdit(dropPlayed = 1, next = NextEdit.NONE, dropExtra = 2), queueEdit(listOf("x", "a", "b", "c"), 1, null))
    }

    @Test
    fun `with nothing next and nothing queued there is nothing to do`() {
        assertEquals(QueueEdit(dropPlayed = 0, next = NextEdit.NONE, dropExtra = 0), queueEdit(listOf("a"), 0, null))
    }
}
