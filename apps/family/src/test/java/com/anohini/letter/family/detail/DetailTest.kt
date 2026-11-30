package com.anohini.letter.family.detail

import com.anohini.letter.family.TEST_ZONE
import com.anohini.letter.family.caption
import com.anohini.letter.family.home.PersonRequest
import com.anohini.letter.family.home.Screens
import com.anohini.letter.family.home.SettingsRequest
import com.anohini.letter.family.letter
import com.anohini.letter.family.tokyoMillis
import com.anohini.letter.family.today.todayNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Mirrors iOS `DetailTests.swift` (A home's detail), plus the screens over Home. */
class DetailTest {

    private val now = tokyoMillis("2026-11-29", 15, 0)

    private fun sent(day: String, on: String) = letter(day, text = "x", sentAt = tokyoMillis(on, 6, 40))

    @Test
    fun `today's three newest notes stand out, the rest wait behind N more notes`() {
        val captions = (1..5).map { caption("c$it", tokyoMillis("2026-11-29", 7 + it, 0)) } + caption("y", tokyoMillis("2026-11-28", 22, 0))
        val notes = todayNotes(captions, now, TEST_ZONE)
        assertEquals(listOf("c5", "c4", "c3"), notes.moments.map { it.id })
        assertEquals(listOf("c2", "c1"), notes.rest.map { it.id })
        assertEquals("2 more notes", moreNotesLabel(notes.rest.size))
        assertEquals("1 more note", moreNotesLabel(1))
        assertNull(moreNotesLabel(0))
        val few = todayNotes(captions.take(2), now, TEST_ZONE)
        assertEquals(2, few.moments.size)
        assertTrue(few.rest.isEmpty())
    }

    @Test
    fun `the letters to page through - today's first, before it arrives, the waiting page`() {
        val today = sent("2026-11-28", on = "2026-11-29")
        val earlier = sent("2026-11-27", on = "2026-11-28")
        assertEquals(listOf(LetterPage.Letter(today), LetterPage.Letter(earlier)), letterShelf(listOf(earlier, today), true, now, TEST_ZONE))
        assertEquals(listOf(LetterPage.Waiting, LetterPage.Letter(earlier)), letterShelf(listOf(earlier), true, now, TEST_ZONE))
        assertEquals(listOf(LetterPage.Waiting), letterShelf(emptyList(), true, now, TEST_ZONE))
        assertTrue(letterShelf(emptyList(), false, now, TEST_ZONE).isEmpty())
        assertNotEquals(LetterPage.Waiting.id, LetterPage.Letter(today).id)
    }

    @Test
    fun `the pager names the day it turns to`() {
        assertEquals("Nov 27", pageLabel(LetterPage.Letter(sent("2026-11-27", on = "2026-11-28"))))
        assertEquals("Today", pageLabel(LetterPage.Waiting))
    }

    @Test
    fun `page dots - newest at the right, at most five, following the page`() {
        assertEquals(PageDots(0, 0), pageDots(0, 1))
        assertEquals(PageDots(3, 2), pageDots(0, 3))
        assertEquals(PageDots(3, 0), pageDots(2, 3))
        assertEquals(PageDots(5, 4), pageDots(0, 14))
        assertEquals(PageDots(5, 2), pageDots(6, 14))
        assertEquals(PageDots(5, 0), pageDots(13, 14))
        assertEquals(PageDots(3, 0), pageDots(20, 3))
    }

    @Test
    fun `a swipe or a chevron turns one page, never past either end`() {
        assertEquals(1, letterPageAfter(0, earlier = true, count = 3))
        assertEquals(2, letterPageAfter(2, earlier = true, count = 3))
        assertEquals(0, letterPageAfter(0, earlier = false, count = 3))
        assertEquals(0, letterPageAfter(4, earlier = true, count = 0))
    }

    @Test
    fun `the postmark carries the letter's day`() {
        assertEquals(Postmark("NOV", "28"), postmark(LocalDate.parse("2026-11-28")))
        assertEquals(Postmark("JAN", "3"), postmark(LocalDate.parse("2027-01-03")))
    }

    @Test
    fun `the frame - who sent the photo now on it`() {
        assertEquals("Haruto · on Mom's frame now", frameNowLine("Haruto", "Mom"))
        assertEquals("On Mom's frame now", frameNowLine(null, "Mom"))
        assertEquals("On Grandparents' frame now", frameNowLine(" ", "Grandparents"))
    }

    @Test
    fun `screens over Home open and close, a removed home's screens close`() {
        val open = Screens().openingDetail("h1").openingPhotos("h1").openingSettings(SettingsRequest("h1", focusPhone = true))
            .sending(true, choosing = "h1").openingPerson(PersonRequest("h1", "p1"))
        assertTrue(open.settings?.focusPhone == true)
        assertEquals("h1", open.sendChoosing)
        val forgotten = open.forgetting("h1")
        assertNull(forgotten.detail)
        assertNull(forgotten.photos)
        assertNull(forgotten.settings)
        assertNull(forgotten.sendChoosing)
        assertNull(forgotten.person)
        assertTrue(forgotten.isSending)
        assertEquals(open, open.forgetting("h9"))
        assertNull(Screens().sending(false, choosing = "h1").sendChoosing)
        assertFalse(Screens().addingHome(true).addingHome(false).isAddingHome)
    }
}
