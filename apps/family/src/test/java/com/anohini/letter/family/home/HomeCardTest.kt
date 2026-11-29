package com.anohini.letter.family.home

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.TEST_ZONE
import com.anohini.letter.family.caption
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.letter
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.notice
import com.anohini.letter.family.sentPhoto
import com.anohini.letter.family.tokyoMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Mirrors iOS `HomeCardTests.swift` (Home cards, Home feed state). */
class HomeCardTest {

    private val now = tokyoMillis("2026-11-29", 15, 0)
    private val mom = Home("h1", "Mom")
    private val dad = Home("h2", "Dad")
    private val grandma = Home("h3", "Grandma")
    private val nov28 = LocalDate.parse("2026-11-28")

    private fun sentToday(source: CaptionSource = CaptionSource.ON_DEVICE, upAt: Long? = null): DailyLetter =
        DailyLetter("2026-11-28", nov28, "Teruko rested.", source, sentAtMillis = tokyoMillis("2026-11-29", 6, 41), upAtMillis = upAt)

    private fun card(home: Home, state: HomeFeedState, pictured: Set<LocalDate> = emptySet()) = homeCard(home, state, pictured, now, TEST_ZONE)

    @Test
    fun `today's letter with Ano's picture - the picture, the sun tag, the letter's route`() {
        val todays = sentToday(upAt = tokyoMillis("2026-11-29", 6, 40))
        val card = card(mom, HomeFeedState().withLetters(listOf(letter("2026-11-27"), todays)), setOf(nov28))
        assertEquals(HomeCardBody.Picture(todays), card.body)
        assertEquals(todays, card.letter)
        assertEquals("6:40", card.upAtLabel)
        assertEquals(CaptionSource.ON_DEVICE, card.stitch)
        assertNull(card.notice)
    }

    @Test
    fun `today's letter without a picture (none drawn, or another day's) - its first lines`() {
        val todays = sentToday(source = CaptionSource.IN_CLOUD)
        val card = card(dad, HomeFeedState().withLetters(listOf(todays)), setOf(LocalDate.parse("2026-11-27")))
        assertEquals(HomeCardBody.Words(todays), card.body)
        assertEquals(CaptionSource.IN_CLOUD, card.stitch)
        // Sent at the deadline without a morning seen: no sun tag.
        assertNull(card.upAtLabel)
    }

    @Test
    fun `no letter yet today - waiting, before the letters are read - nothing`() {
        val yesterdays = letter("2026-11-27", sentAt = tokyoMillis("2026-11-28", 6, 30), upAt = tokyoMillis("2026-11-28", 6, 30), source = CaptionSource.IN_CLOUD)
        val early = card(mom, HomeFeedState().withLetters(listOf(yesterdays)))
        assertEquals(HomeCardBody.Waiting, early.body)
        assertNull(early.letter)
        assertNull(early.upAtLabel)
        // Without a letter the stitch is Warm Gold.
        assertEquals(CaptionSource.ON_DEVICE, early.stitch)
        assertEquals(HomeCardBody.Waiting, card(mom, HomeFeedState().withLetters(emptyList())).body)
        assertEquals(HomeCardBody.Loading, card(mom, HomeFeedState()).body)
    }

    @Test
    fun `a recent notice lies on the card, an old one does not`() {
        val state = HomeFeedState().withLetters(emptyList())
            .withNotices(listOf(notice("old", tokyoMillis("2026-11-27", 9, 0)), notice("n", tokyoMillis("2026-11-29", 9, 0))))
        assertEquals("n", card(dad, state).notice?.id)
        assertNull(card(dad, HomeFeedState().withNotices(listOf(notice("old", tokyoMillis("2026-11-27", 9, 0))))).notice)
    }

    @Test
    fun `today's letter - sent or up today, a letter without either counts from the morning after its day`() {
        assertEquals(sentToday(), todaysLetter(listOf(sentToday()), now, TEST_ZONE))
        val upOnly = letter("2026-11-28", upAt = tokyoMillis("2026-11-29", 7, 0))
        assertEquals(upOnly, todaysLetter(listOf(upOnly), now, TEST_ZONE))
        val sentYesterday = letter("2026-11-27", sentAt = tokyoMillis("2026-11-28", 6, 0))
        assertNull(todaysLetter(listOf(sentYesterday), now, TEST_ZONE))
        assertEquals(letter("2026-11-28"), todaysLetter(listOf(letter("2026-11-28")), now, TEST_ZONE))
        assertNull(todaysLetter(listOf(letter("2026-11-27")), now, TEST_ZONE))
        assertNull(todaysLetter(emptyList(), now, TEST_ZONE))
        // Only the newest letter counts.
        assertNull(todaysLetter(listOf(sentYesterday, letter("2026-11-26")), now, TEST_ZONE))
    }

    @Test
    fun `a card with a notice comes first, otherwise the family's order`() {
        val noticed = HomeFeedState().withLetters(emptyList()).withNotices(listOf(notice("n", tokyoMillis("2026-11-29", 9, 0))))
        val states = mapOf("h1" to HomeFeedState().withLetters(emptyList()), "h2" to noticed, "h3" to noticed)
        assertEquals(listOf("h2", "h3", "h1"), homeCards(HomeList(listOf(mom, dad, grandma)), states, emptyMap(), now, TEST_ZONE).map { it.id })
        val quiet = homeCards(HomeList(listOf(dad, mom)), emptyMap(), emptyMap(), now, TEST_ZONE)
        assertEquals(listOf("h2", "h1"), quiet.map { it.id })
        assertEquals(listOf(HomeCardBody.Loading, HomeCardBody.Loading), quiet.map { it.body })
    }

    @Test
    fun `pictures are looked up per home`() {
        val state = HomeFeedState().withLetters(listOf(sentToday()))
        val cards = homeCards(HomeList(listOf(mom, dad)), mapOf("h1" to state, "h2" to state), mapOf("h2" to setOf(nov28)), now, TEST_ZONE)
        assertEquals(listOf(HomeCardBody.Words(sentToday()), HomeCardBody.Picture(sentToday())), cards.map { it.body })
    }

    @Test
    fun `the waiting line names the person, TalkBack reads a card as one button`() {
        assertEquals("Ano's letter comes\nwhen Mom is up.", waitingText("Mom"))
        val todays = card(mom, HomeFeedState().withLetters(listOf(sentToday(upAt = tokyoMillis("2026-11-29", 6, 40)))))
        assertEquals("Mom, up at 6:40. Ano's letter about Nov 28, written on the home terminal", homeCardSpoken(todays))
        val cloud = card(dad, HomeFeedState().withLetters(listOf(sentToday(source = CaptionSource.IN_CLOUD))))
        assertEquals("Dad. Ano's letter about Nov 28, written in the cloud", homeCardSpoken(cloud))
        assertEquals("Mom. Ano's letter comes when Mom is up.", homeCardSpoken(card(mom, HomeFeedState().withLetters(emptyList()))))
        assertEquals("Mom", homeCardSpoken(card(mom, HomeFeedState())))
    }

    @Test
    fun `the notice strip - the kiosk's line and when, without its full stop`() {
        val today = notice("n", tokyoMillis("2026-11-29", 9, 0), "No movement seen yet this morning.")
        assertEquals("No movement seen yet this morning (9:00)", noticeLine(today, now, TEST_ZONE))
        val yesterday = notice("n", tokyoMillis("2026-11-28", 21, 5), "Up in the night")
        assertEquals("Up in the night (Yesterday, 21:05)", noticeLine(yesterday, now, TEST_ZONE))
        assertEquals("Notice for Dad: No movement seen yet this morning (9:00)", noticeSpoken("Dad", today, now, TEST_ZONE))
    }

    @Test
    fun `the date at the top of Home and the clock`() {
        assertEquals("Sun, Nov 29", headerDateLabel(LocalDate.parse("2026-11-29")))
        assertEquals("7:05", clockLabel(tokyoMillis("2026-11-29", 7, 5), TEST_ZONE))
    }

    @Test
    fun `listener updates are copies, an error keeps the notes shown`() {
        val start = HomeFeedState()
        assertFalse(start.captionsLoaded)
        val loaded = start.withCaptions(listOf(caption("a", 1)))
        assertTrue(loaded.captionsLoaded)
        assertTrue(start.captions.isEmpty())
        val broken = loaded.withCaptionError(RemoteErrorKind.NETWORK)
        assertEquals(listOf("a"), broken.captions.map { it.id })
        assertEquals("Can't reach home right now.", broken.errorMessage)
        assertNull(broken.withCaptions(emptyList()).errorMessage)
    }

    @Test
    fun `letters, notices and photos`() {
        val state = HomeFeedState()
        assertTrue(state.lettersUnavailable().lettersLoaded)
        assertEquals(1, state.withLetters(listOf(letter("2026-11-28"))).letters.size)
        assertEquals(1, state.withNotices(listOf(notice("n", 1))).notices.size)
        val photos = listOf(sentPhoto("p2", 2, from = "Haruto"), sentPhoto("p1", 1))
        assertEquals("p2", state.withPhotos(photos).latestPhoto?.id)
        assertEquals("Haruto", state.withPhotos(photos).latestPhoto?.from)
        assertNull(state.latestPhoto)
    }
}
