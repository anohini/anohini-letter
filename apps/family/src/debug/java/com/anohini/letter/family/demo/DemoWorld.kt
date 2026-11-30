package com.anohini.letter.family.demo

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.currentWeek
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.people.Person
import com.anohini.letter.family.people.Portrait
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.ui.Sketch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Which made-up homes the demo shows (`--es demo <name>`). */
enum class DemoMode(val extra: String) {
    /** Mom and Dad, both with today's letter and Ano's picture. */
    TWO("homes"),
    /** Mom alone. */
    ONE("one"),
    /** Every card state: Dad's notice on top with his letter's first lines, Mom's picture, Grandma not up yet. */
    STATES("states"),
    /** Early: Mom not up yet, Dad's picture. */
    WAITING("waiting"),
    /** The first run's pairing screen, filled in. */
    PAIRING("pairing");

    companion object {
        fun of(extra: String?): DemoMode? = entries.firstOrNull { it.extra == extra }
    }
}

private const val MOM_LETTER =
    "Teruko came back from the field around ten and had tea by the window. In the afternoon she looked at the photo Haruto sent for a while. The cat came to the veranda again."
private const val MOM_EARLIER = "Teruko spent the morning in the field and had a long call in the afternoon. The cat slept on the veranda."
private const val DAD_LETTER =
    "He read the newspaper at the low table all morning and went out for a walk after lunch. A neighbour came by with persimmons in the evening, and they talked on the step for a while."
private const val DIGEST_TEXT =
    "A quiet week with a rhythm: the field on most mornings, tea by the window in the afternoon. Thursday was tea with friends. The cat came by three times."

/**
 * Debug builds only: the made-up homes of one demo mode (the approved mockups' family), as
 * iOS `DemoHomes.swift` makes them. Never written anywhere.
 */
class DemoWorld(private val now: Long, private val zone: ZoneId, val mode: DemoMode, val screen: String?) {

    val mom = Home("demo-mom", "Mom")
    val dad = Home("demo-dad", "Dad")
    val grandma = Home("demo-grandma", "Grandma")

    private val today: LocalDate = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    private val yesterday: LocalDate = today.minusDays(1)

    private fun at(day: LocalDate, hour: Int, minute: Int): Long = day.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    val homes: List<Home>
        get() = when (mode) {
            DemoMode.TWO, DemoMode.WAITING -> listOf(mom, dad)
            DemoMode.ONE -> listOf(mom)
            DemoMode.STATES -> listOf(mom, dad, grandma)
            DemoMode.PAIRING -> emptyList()
        }

    /** Mom's home terminal (for "Added on the home terminal"). */
    val kioskUid = "demo-kiosk"

    /** Teruko, added on Mom's terminal (her card opens with `--es demoScreen person`). */
    val terukoId = "demo-teruko"

    fun letters(householdId: String): List<DailyLetter> = when (householdId) {
        mom.householdId -> if (mode == DemoMode.WAITING) listOf(letter(today.minusDays(2), MOM_EARLIER, CaptionSource.ON_DEVICE, at(yesterday, 6, 25))) else momLetters()
        dad.householdId -> when (mode) {
            DemoMode.STATES -> listOf(dadLetter(sentAt = at(today, 9, 0), upAt = null))
            DemoMode.WAITING -> listOf(dadLetter(at(today, 5, 51), at(today, 5, 50)))
            else -> listOf(dadLetter(at(today, 7, 16), at(today, 7, 15)))
        }
        grandma.householdId -> listOf(letter(today.minusDays(2), "She baked bread in the morning and read by the window.", CaptionSource.ON_DEVICE, at(yesterday, 6, 10)))
        else -> emptyList()
    }

    fun captions(householdId: String): List<CaptionEntry> {
        if (householdId != mom.householdId || mode == DemoMode.WAITING) return emptyList()
        return listOf(
            CaptionEntry("m1", at(today, 6, 48), "Opening the curtains in the living room", CaptionSource.ON_DEVICE),
            CaptionEntry("m2", at(today, 6, 55), "Making tea in the kitchen", CaptionSource.IN_CLOUD),
            CaptionEntry("m3", at(today, 7, 5), "Having breakfast at the table", CaptionSource.ON_DEVICE),
            CaptionEntry("m4", at(today, 8, 31), "Sitting at the table with a cup", CaptionSource.ON_DEVICE),
            CaptionEntry("m5", at(today, 9, 12), "Watering the plants on the veranda", CaptionSource.ON_DEVICE)
        ).filter { it.capturedAtMillis <= now }
    }

    fun notices(householdId: String): List<AnomalyNotice> {
        if (householdId != dad.householdId || mode != DemoMode.STATES) return emptyList()
        return listOf(AnomalyNotice("late", at(today, 9, 0), AnomalyNotice.Kind.LATE_WAKE_UP, "No movement yet this morning."))
    }

    fun photos(): Map<String, List<SentPhoto>> {
        val all = PHOTOS.map { entry ->
            SentPhoto("mom-${entry.id}", at(today.minusDays(entry.daysAgo), 18, 0), sketchJpeg(entry.sketch, entry.pixelWidth), entry.note, entry.from)
        }
        val forDad = listOf(2, 5, 11, 3, 8).map { index ->
            val entry = PHOTOS[index]
            SentPhoto("dad-${entry.id}", at(today.minusDays(entry.daysAgo), 18, 0), sketchJpeg(entry.sketch, entry.pixelWidth), entry.note, entry.from)
        }
        val waiting = mode == DemoMode.WAITING
        return mapOf(mom.householdId to if (waiting) emptyList() else all, dad.householdId to forDad, grandma.householdId to emptyList())
    }

    /** Mom's people: Teruko added on the terminal (with her portrait), Haruto added by this phone (not drawn yet). */
    fun people(): Map<String, List<Person>> {
        val teruko = Person(terukoId, "Teruko", sketchJpeg(MOM_CHARACTER, 512), kioskUid, at(today.minusDays(9), 10, 0))
        val haruto = Person("demo-haruto", "Haruto", sketchJpeg(HARUTO_PHOTO, 480), DEMO_UID, at(today.minusDays(2), 18, 0))
        return mapOf(mom.householdId to listOf(teruko, haruto))
    }

    fun portraits(): Map<String, List<Portrait>> =
        mapOf(mom.householdId to listOf(Portrait(terukoId, sketchJpeg(MOM_CHARACTER, 512), "demo")))

    fun illustrations(): Map<String, List<Illustration>> {
        val momPicture = Illustration(yesterday, sketchJpeg(MOM_WATERING, 900), "demo")
        val dadPicture = Illustration(yesterday, sketchJpeg(DAD_READING, 900), "demo")
        return mapOf(
            mom.householdId to listOf(momPicture),
            dad.householdId to if (mode == DemoMode.TWO || mode == DemoMode.WAITING) listOf(dadPicture) else emptyList()
        )
    }

    fun digests(): Map<String, WeeklyDigest> =
        mapOf(mom.householdId to WeeklyDigest(currentWeek(now, zone).startMillis, DIGEST_TEXT, 32))

    private fun momLetters(): List<DailyLetter> = listOf(
        DailyLetter(yesterday.toString(), yesterday, MOM_LETTER, CaptionSource.ON_DEVICE, sentAtMillis = at(today, 6, 41), upAtMillis = at(today, 6, 40)),
        letter(today.minusDays(2), MOM_EARLIER, CaptionSource.IN_CLOUD, at(yesterday, 6, 25)),
        letter(today.minusDays(3), "A friend came by with persimmons, and they sat on the veranda until the sun went down.", CaptionSource.ON_DEVICE, at(today.minusDays(2), 6, 50))
    )

    private fun dadLetter(sentAt: Long, upAt: Long?): DailyLetter =
        DailyLetter(yesterday.toString(), yesterday, DAD_LETTER, CaptionSource.IN_CLOUD, sentAtMillis = sentAt, upAtMillis = upAt)

    private fun letter(day: LocalDate, text: String, source: CaptionSource, upAt: Long): DailyLetter =
        DailyLetter(day.toString(), day, text, source, sentAtMillis = upAt + 60_000L, upAtMillis = upAt)
}

/** One made-up photo: who sent it, how many days ago, the words and the drawing. */
private class DemoPhoto(val id: String, val from: String, val daysAgo: Long, val note: String, val sketch: Sketch, val pixelWidth: Int = 480)

/** Twelve photos for Mom, newest first: Haruto's basketball photo (on her frame now) and eleven older ones. */
private val PHOTOS = listOf(
    DemoPhoto("won", "Haruto", 2, "We won on Sunday!", HARUTO_PHOTO, 640),
    DemoPhoto("cake", "Miho", 5, "Happy birthday, Mom!", CAKE),
    DemoPhoto("hills", "Kenichi", 9, "The hills this morning", HILLS),
    DemoPhoto("flower", "Haruto", 11, "From the school garden", FLOWER),
    DemoPhoto("cat", "Miho", 14, "Your cat's cousin", CAT),
    DemoPhoto("sunset", "Kenichi", 17, "Sunset by the sea", SUNSET),
    DemoPhoto("kids", "Haruto", 20, "Me and Sora", KIDS),
    DemoPhoto("persimmon", "Miho", 23, "The first persimmon", PERSIMMON),
    DemoPhoto("fuji", "Kenichi", 26, "Snow on the top already", SNOWY_PEAK),
    DemoPhoto("tea", "Haruto", 29, "Tea time like you", TEA),
    DemoPhoto("leaves", "Miho", 32, "Leaves from the park", LEAVES),
    DemoPhoto("boat", "Kenichi", 35, "Out on the bay", BOAT)
)
