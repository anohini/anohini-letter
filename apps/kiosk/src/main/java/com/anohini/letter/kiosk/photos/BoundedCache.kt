package com.anohini.letter.kiosk.photos

/**
 * Small least-recently-used cache. The entry map is replaced, never mutated, so
 * readers always see a consistent snapshot. Released values are simply dropped:
 * Compose may still be drawing one during a crossfade, so they are never recycled
 * by hand; the garbage collector frees them.
 */
class BoundedCache<V : Any>(private val maxEntries: Int) {

    /** Insertion order is recency order: the last key is the most recently used. */
    @Volatile
    private var entries: Map<String, V> = emptyMap()

    @Synchronized
    fun get(key: String): V? {
        val value = entries[key] ?: return null
        entries = (entries - key) + (key to value)
        return value
    }

    @Synchronized
    fun put(key: String, value: V) {
        val updated = (entries - key) + (key to value)
        entries = updated.entries.toList().takeLast(maxEntries).associate { it.key to it.value }
    }

    /** Drops every entry whose key is not in [keys] (for example, photos that left the list). */
    @Synchronized
    fun retainOnly(keys: Set<String>) {
        entries = entries.filterKeys { it in keys }
    }

    fun keys(): Set<String> = entries.keys
}
