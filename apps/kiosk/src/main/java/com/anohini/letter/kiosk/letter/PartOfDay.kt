package com.anohini.letter.kiosk.letter

import java.time.LocalTime

/*
 * The part of the day a note's local time falls in, given with each note line of the letter
 * prompt ("17:33 (evening) ..."). A small on-device model copies the times it sees, so it is
 * handed the words instead of converting a clock time itself. The letter prompt's time rule
 * names the matching plain words ("in the morning", "around noon", "in the afternoon",
 * "in the evening", "at night").
 */

/** A part of the day, with the [label] the note line carries. */
enum class PartOfDay(val label: String) {
    MORNING("morning"),
    AROUND_NOON("around noon"),
    AFTERNOON("afternoon"),
    EVENING("evening"),
    NIGHT("night")
}

/** Morning 04:00-10:59, around noon 11:00-12:59, afternoon 13:00-16:59, evening 17:00-20:59, night 21:00-03:59. */
fun partOfDay(time: LocalTime): PartOfDay = when (time.hour) {
    in 4..10 -> PartOfDay.MORNING
    in 11..12 -> PartOfDay.AROUND_NOON
    in 13..16 -> PartOfDay.AFTERNOON
    in 17..20 -> PartOfDay.EVENING
    else -> PartOfDay.NIGHT
}
