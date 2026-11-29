package com.anohini.letter.family.home

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.notices.recentNotices
import com.anohini.letter.family.timeline.dayLabel
import com.anohini.letter.family.today.letterDayLabel
import com.anohini.letter.family.today.letterPages
import com.anohini.letter.family.today.morningUpAt
import com.anohini.letter.family.today.wakeUpLabel
import java.time.LocalDate
import java.time.ZoneId

/*
 * Home (owner, 2026-11-29: "UI/UX is what wins"): one compact felt card per home, two to a
 * screen, under today's date. A card shows today's letter: Ano's picture of it, or (no
 * picture) its first lines on paper; before today's letter arrives, an envelope and when it
 * comes. A notice lies on top of its card as a red strip, and that card comes first;
 * otherwise the cards keep the family's order. A tap opens the home's detail.
 * iOS: `HomeCard.swift`.
 */

/** What fills a home's card. */
sealed interface HomeCardBody {
    /** The letters were not read yet: nothing shows. */
    data object Loading : HomeCardBody

    /** Today's letter with Ano's picture of it. */
    data class Picture(val letter: DailyLetter) : HomeCardBody

    /** Today's letter without a picture (no character, or not drawn yet): its first lines. */
    data class Words(val letter: DailyLetter) : HomeCardBody

    /** No letter yet today: the envelope and when it comes. */
    data object Waiting : HomeCardBody
}

/** One home's card on Home. */
data class HomeCard(
    val home: Home,
    /** The home's newest notice of the last 24 hours: a red felt strip on top of the card. */
    val notice: AnomalyNotice?,
    /** "6:40": the sun tag, only once today's letter has arrived with her morning. */
    val upAtLabel: String?,
    val body: HomeCardBody
) {
    val id: String
        get() = home.householdId

    /** Today's letter on the card, if any (its route patch sits at the end of the bar). */
    val letter: DailyLetter?
        get() = when (body) {
            is HomeCardBody.Picture -> body.letter
            is HomeCardBody.Words -> body.letter
            HomeCardBody.Loading, HomeCardBody.Waiting -> null
        }

    /** The card's stitch: gold when written on the home terminal, silver in the cloud; Warm Gold without a letter. */
    val stitch: CaptionSource
        get() = letter?.source ?: CaptionSource.ON_DEVICE
}

/**
 * The newest letter when it arrived today: sent today (or her morning was today). A letter
 * without either time counts from the morning after its day, when it would be sent.
 */
fun todaysLetter(letters: List<DailyLetter>, nowMillis: Long, zone: ZoneId): DailyLetter? {
    val newest = letterPages(letters).firstOrNull() ?: return null
    val today = localDate(nowMillis, zone)
    val times = listOfNotNull(newest.sentAtMillis, newest.upAtMillis)
    val arrived = if (times.isEmpty()) {
        newest.day >= today.minusDays(1)
    } else {
        times.any { localDate(it, zone) == today }
    }
    return newest.takeIf { arrived }
}

/** The card of [home] from its live [state]; [picturedDays] are the days Ano's picture is shown for. */
fun homeCard(home: Home, state: HomeFeedState, picturedDays: Set<LocalDate>, nowMillis: Long, zone: ZoneId): HomeCard {
    val letter = todaysLetter(state.letters, nowMillis, zone)
    val body = when {
        letter != null && letter.day in picturedDays -> HomeCardBody.Picture(letter)
        letter != null -> HomeCardBody.Words(letter)
        state.lettersLoaded -> HomeCardBody.Waiting
        else -> HomeCardBody.Loading
    }
    return HomeCard(
        home = home,
        notice = recentNotices(state.notices, nowMillis).firstOrNull(),
        upAtLabel = morningUpAt(state.letters, nowMillis, zone)?.let { wakeUpLabel(it, zone) },
        body = body
    )
}

/** One card per home: those with a notice first, then the rest, each in the family's order. */
fun homeCards(
    homes: HomeList,
    states: Map<String, HomeFeedState>,
    picturedDays: Map<String, Set<LocalDate>>,
    nowMillis: Long,
    zone: ZoneId
): List<HomeCard> {
    val cards = homes.homes.map { home ->
        val id = home.householdId
        homeCard(home, states[id] ?: HomeFeedState(), picturedDays[id].orEmpty(), nowMillis, zone)
    }
    return cards.filter { it.notice != null } + cards.filter { it.notice == null }
}

/** The line on a card (and a detail) before today's letter, on two lines. */
fun waitingText(label: String): String = "Ano's letter comes\nwhen $label is up."

/** What TalkBack says for a card (read as one button; the notice strip speaks for itself). */
fun homeCardSpoken(card: HomeCard): String {
    val name = card.upAtLabel?.let { "${card.home.label}, up at $it" } ?: card.home.label
    val letter = card.letter
    return when {
        letter != null -> "$name. Ano's letter about ${letterDayLabel(letter.day)}, ${writtenWhere(letter.source)}"
        card.body == HomeCardBody.Waiting -> "$name. ${waitingText(card.home.label).replace("\n", " ")}"
        else -> name
    }
}

/** "written on the home terminal" / "written in the cloud". */
internal fun writtenWhere(source: CaptionSource): String = when (source) {
    CaptionSource.ON_DEVICE -> "written on the home terminal"
    CaptionSource.IN_CLOUD -> "written in the cloud"
}

/** The notice strip's line: the kiosk's words without their full stop, and when ("9:00" today, "Yesterday, 21:05" before). */
fun noticeLine(notice: AnomalyNotice, nowMillis: Long, zone: ZoneId): String {
    val words = notice.message.removeSuffix(".")
    val day = localDate(notice.detectedAtMillis, zone)
    val today = localDate(nowMillis, zone)
    val clock = clockLabel(notice.detectedAtMillis, zone)
    val time = if (day == today) clock else "${dayLabel(day, today)}, $clock"
    return "$words ($time)"
}

/** What TalkBack says for a notice strip: whose home, then its line. */
fun noticeSpoken(label: String, notice: AnomalyNotice, nowMillis: Long, zone: ZoneId): String =
    "Notice for $label: ${noticeLine(notice, nowMillis, zone)}"
