package com.anohini.letter.kiosk.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoundedCacheTest {

    @Test
    fun `stores and returns values`() {
        val cache = BoundedCache<String>(maxEntries = 2)
        cache.put("a", "A")
        assertEquals("A", cache.get("a"))
        assertNull(cache.get("b"))
    }

    @Test
    fun `evicts the least recently used entry beyond the bound`() {
        val cache = BoundedCache<String>(maxEntries = 2)
        cache.put("a", "A")
        cache.put("b", "B")
        cache.get("a")
        cache.put("c", "C")
        assertEquals(setOf("a", "c"), cache.keys())
    }

    @Test
    fun `retainOnly releases entries that left the list`() {
        val cache = BoundedCache<String>(maxEntries = 3)
        cache.put("a", "A")
        cache.put("b", "B")
        cache.retainOnly(setOf("b", "x"))
        assertEquals(setOf("b"), cache.keys())
    }
}
