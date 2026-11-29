package com.anohini.letter.family.detail

import com.anohini.letter.family.home.todaysLetter
import com.anohini.letter.family.household.possessive
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.photos.trimmedOrNull
import com.anohini.letter.family.today.letterDayLabel
import com.anohini.letter.family.today.letterPages
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/*
 * A home's detail (tap a card on Home): today's letter on paper with its postmark, earlier
 * days behind it ("< Nov 27" and a swipe), "Call", today's newest moments with the rest
 * behind "N more notes", the photo on the frame now, and the weekly digest.
 * iOS: `LetterShelf.swift`.
 */

/** At most this many dots under the letter. */
const val MAX_PAGE_DOTS = 5

/** One page of the letters on a detail, newest first. */
sealed interface LetterPage {
    val id: String

    /** Today's letter has not come yet: the envelope and when it comes. */
    data object Waiting : LetterPage {
        override val id: String = "waiting"
    }

    data class Letter(val letter: DailyLetter) : LetterPage {
        override val id: String
            get() = "letter-${letter.id}"
    }
}

/**
 * The pages: today's letter first; before it arrives (once the letters are read), the
 * waiting page, then the earlier days. Nothing before the letters are read.
 */
fun letterShelf(letters: List<DailyLetter>, lettersLoaded: Boolean, nowMillis: Long, zone: ZoneId): List<LetterPage> {
    val pages = letterPages(letters).map { LetterPage.Letter(it) }
    if (!lettersLoaded || todaysLetter(letters, nowMillis, zone) != null) return pages
    return listOf(LetterPage.Waiting) + pages
}

/** The pager's words for the page it turns to: "Nov 27", or "Today" for the waiting page. */
fun pageLabel(page: LetterPage): String = when (page) {
    LetterPage.Waiting -> "Today"
    is LetterPage.Letter -> letterDayLabel(page.letter.day)
}

/** The dots under the letter: how many, and which one is the page shown (0 is the left). */
data class PageDots(val count: Int, val current: Int)

/** Dots for [page] of [count], the newest at the right: none for a single page, at most [maxDots], the window following the page shown. */
fun pageDots(page: Int, count: Int, maxDots: Int = MAX_PAGE_DOTS): PageDots {
    if (count <= 1 || maxDots <= 0) return PageDots(0, 0)
    val shownPage = page.coerceIn(0, count - 1)
    val shown = minOf(count, maxDots)
    val start = (shownPage - (shown - 1) / 2).coerceIn(0, count - shown)
    return PageDots(shown, shown - 1 - (shownPage - start))
}

/** The page to show after a swipe or a chevron: one step, never past either end. */
fun letterPageAfter(page: Int, earlier: Boolean, count: Int): Int {
    if (count <= 0) return 0
    return (page + if (earlier) 1 else -1).coerceIn(0, count - 1)
}

/** "2 more notes" under today's moments; null when there are no more. */
fun moreNotesLabel(count: Int): String? = when {
    count < 1 -> null
    count == 1 -> "1 more note"
    else -> "$count more notes"
}

/** The letter's postmark: its day as "NOV" over "28". */
data class Postmark(val month: String, val day: String)

fun postmark(day: LocalDate): Postmark =
    Postmark(month = letterDayLabel(day).substringBefore(' ').uppercase(Locale.US), day = day.dayOfMonth.toString())

/** Under the photo on the frame now: who sent it, and whose frame. */
fun frameNowLine(from: String?, label: String): String {
    val frame = "${possessive(label)} frame now"
    val sender = trimmedOrNull(from) ?: return "On $frame"
    return "$sender · on $frame"
}
