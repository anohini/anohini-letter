package com.anohini.letter.kiosk.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class DebugClockSwitchTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val today = LocalDate.of(2026, 11, 29)
    private var now = LocalDateTime.of(today, LocalTime.of(14, 23, 41))

    private fun millis(time: LocalDateTime): Long = time.atZone(zone).toInstant().toEpochMilli()

    private class MemoryStore(var saved: DebugClock = DebugClock.REAL) : DebugClockStore {
        val writes = mutableListOf<DebugClock>()
        override fun load(): DebugClock = saved
        override fun save(clock: DebugClock) {
            saved = clock
            writes += clock
        }
    }

    private fun switch(store: DebugClockStore?) = DebugClockSwitch(store = store, now = { now }, zone = { zone })

    @Test
    fun `it starts on what the store remembers, and starting writes nothing`() {
        val store = MemoryStore(saved = DebugClock(-438L))
        assertEquals(DebugClock(-438L), switch(store).clock.value)
        assertTrue(store.writes.isEmpty())
        assertEquals(DebugClock.REAL, switch(null).clock.value)
    }

    @Test
    fun `a toggle sets 7 05 now, and is remembered for the next start`() {
        val store = MemoryStore()
        val clock = switch(store)
        clock.toggle()
        assertEquals(DebugClock(-438L), clock.clock.value)
        assertEquals(listOf(DebugClock(-438L)), store.writes)
        assertEquals("a restart keeps it", DebugClock(-438L), switch(store).clock.value)
    }

    @Test
    fun `toggled again it is real time at once`() {
        val store = MemoryStore()
        val clock = switch(store)
        clock.toggle()
        now = now.plusMinutes(30)
        clock.toggle()
        assertEquals(DebugClock.REAL, clock.clock.value)
        assertEquals(DebugClock.REAL, store.saved)
    }

    @Test
    fun `the morning time follows the clock`() {
        val clock = switch(MemoryStore())
        val morning = millis(LocalDateTime.of(today, LocalTime.of(14, 40, 12)))
        assertEquals(morning, clock.upAtMillis(morning))
        clock.toggle()
        assertEquals(millis(LocalDateTime.of(today, LocalTime.of(7, 22, 12))), clock.upAtMillis(morning))
    }
}
