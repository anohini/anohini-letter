package com.anohini.letter.kiosk.letter

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class PartOfDayTest {

    @Test
    fun `each part of the day starts and ends where it should`() {
        listOf(
            LocalTime.of(4, 0) to PartOfDay.MORNING,
            LocalTime.of(10, 59) to PartOfDay.MORNING,
            LocalTime.of(11, 0) to PartOfDay.AROUND_NOON,
            LocalTime.of(12, 59) to PartOfDay.AROUND_NOON,
            LocalTime.of(13, 0) to PartOfDay.AFTERNOON,
            LocalTime.of(16, 59) to PartOfDay.AFTERNOON,
            LocalTime.of(17, 0) to PartOfDay.EVENING,
            LocalTime.of(20, 59) to PartOfDay.EVENING,
            LocalTime.of(21, 0) to PartOfDay.NIGHT,
            LocalTime.of(23, 59) to PartOfDay.NIGHT,
            LocalTime.of(0, 0) to PartOfDay.NIGHT,
            LocalTime.of(3, 59) to PartOfDay.NIGHT
        ).forEach { (time, part) -> assertEquals("at $time", part, partOfDay(time)) }
    }

    @Test
    fun `the labels are the words given with each note line`() {
        assertEquals(
            listOf("morning", "around noon", "afternoon", "evening", "night"),
            PartOfDay.entries.map { it.label }
        )
    }
}
