package com.anohini.letter.family.demo

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.DigestRepository
import com.anohini.letter.family.digest.DigestWriter
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.HomeStore
import com.anohini.letter.family.household.KeyValueStorage
import com.anohini.letter.family.household.Membership
import com.anohini.letter.family.household.PairingCodeRecord
import com.anohini.letter.family.household.PairingRepository
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterFeed
import com.anohini.letter.family.notices.NoticeFeed
import com.anohini.letter.family.photos.EncodedPhoto
import com.anohini.letter.family.photos.PhotoNote
import com.anohini.letter.family.photos.PhotoRepository
import com.anohini.letter.family.photos.SenderNameStore
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.pictures.CharacterImage
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.pictures.PaintRequest
import com.anohini.letter.family.pictures.PicturePainter
import com.anohini.letter.family.pictures.PictureRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/*
 * Debug builds only: every port of the family app in memory, for the demo. Nothing is written
 * anywhere: "Send" adds the photo to memory, photos taken off leave memory, numbers and homes
 * stay in memory, pairing accepts only the demo code.
 */

/** A pause so the demo's progress shows, as on a real connection. */
private const val DEMO_WAIT_MILLIS = 800L

/** The one code the demo pairs with (the mockup's). */
internal const val DEMO_CODE = "482913"
internal const val DEMO_NEW_HOME = "demo-new"
internal const val DEMO_UID = "demo-uid"

internal class DemoAuth : FamilyAuth {
    override suspend fun currentOrAnonymousUid(): String = DEMO_UID
}

internal class DemoPairingRepository(private val nowMillis: Long) : PairingRepository {
    override suspend fun findPairingCode(code: String): PairingCodeRecord? =
        PairingCodeRecord(DEMO_NEW_HOME, nowMillis + 3_600_000L).takeIf { code == DEMO_CODE }

    override suspend fun joinHousehold(householdId: String, uid: String, code: String) {
        delay(DEMO_WAIT_MILLIS)
    }

    override suspend fun membership(householdId: String, uid: String): Membership = Membership.MEMBER
}

internal class DemoHomeStore(initial: HomeList) : HomeStore {
    private val homes = MutableStateFlow(initial)
    override suspend fun load(uid: String): HomeList = homes.value
    override suspend fun save(uid: String, homes: HomeList): Boolean {
        this.homes.value = homes
        return true
    }
}

internal class MemoryStorage(initial: Map<String, String>) : KeyValueStorage {
    private val values = MutableStateFlow(initial)
    override suspend fun string(key: String): String? = values.value[key]
    override suspend fun set(key: String, value: String): Boolean {
        values.update { it + (key to value) }
        return true
    }
    override suspend fun remove(key: String) = values.update { it - key }
}

internal class DemoFeeds(private val world: DemoWorld) : CaptionFeed, LetterFeed, NoticeFeed {
    override fun captions(householdId: String): Flow<List<CaptionEntry>> = flowOf(world.captions(householdId))
    override fun letters(householdId: String): Flow<List<DailyLetter>> = flowOf(world.letters(householdId))
    override fun notices(householdId: String): Flow<List<AnomalyNotice>> = flowOf(world.notices(householdId))
}

/** The made-up photos are drawn off the main thread, on first read; "Send" and taking off change memory only. */
internal class DemoPhotoRepository(initial: () -> Map<String, List<SentPhoto>>, private val nowMillis: () -> Long) : PhotoRepository {
    private val drawn by lazy(initial)
    private val changed = MutableStateFlow<Map<String, List<SentPhoto>>?>(null)

    override suspend fun add(householdId: String, photo: EncodedPhoto, note: PhotoNote?) {
        delay(DEMO_WAIT_MILLIS)
        val sent = SentPhoto("sent-${nowMillis()}-$householdId", nowMillis(), photo.jpeg, note?.text, note?.from)
        changed.update { all -> (all ?: drawn).let { it + (householdId to listOf(sent) + it[householdId].orEmpty()) } }
    }

    override fun photos(householdId: String): Flow<List<SentPhoto>> =
        changed.map { (it ?: drawn)[householdId].orEmpty() }.flowOn(Dispatchers.Default)

    override suspend fun delete(householdId: String, photoId: String) = delete(householdId, listOf(photoId))

    override suspend fun delete(householdId: String, photoIds: List<String>) {
        delay(DEMO_WAIT_MILLIS)
        changed.update { all -> (all ?: drawn).let { it + (householdId to it[householdId].orEmpty().filterNot { photo -> photo.id in photoIds }) } }
    }
}

/** The made-up character and pictures, drawn off the main thread on first read. */
internal class DemoPictureRepository(
    characters: () -> Map<String, CharacterImage>,
    illustrations: () -> Map<String, List<Illustration>>
) : PictureRepository {
    private val drawnCharacters by lazy(characters)
    private val drawnIllustrations by lazy(illustrations)
    private val changed = MutableStateFlow<Map<String, CharacterImage>?>(null)

    override fun character(householdId: String): Flow<CharacterImage?> =
        changed.map { (it ?: drawnCharacters)[householdId] }.flowOn(Dispatchers.Default)

    override suspend fun saveCharacter(householdId: String, jpeg: ByteArray) {
        delay(DEMO_WAIT_MILLIS)
        changed.update { (it ?: drawnCharacters) + (householdId to CharacterImage(jpeg)) }
    }

    override suspend fun removeCharacter(householdId: String) = changed.update { (it ?: drawnCharacters) - householdId }

    override fun illustrations(householdId: String): Flow<List<Illustration>> =
        flow { emit(drawnIllustrations[householdId].orEmpty()) }.flowOn(Dispatchers.Default)

    override suspend fun findIllustration(householdId: String, day: LocalDate): Illustration? =
        drawnIllustrations[householdId]?.firstOrNull { it.day == day }

    override suspend fun createIllustration(householdId: String, illustration: Illustration) = Unit
}

/** Draws the demo character for any photo; never a day's picture (the demo letters have no scene). */
internal class DemoPainter(private val character: () -> ByteArray) : PicturePainter {
    override val modelName: String = "demo"
    override suspend fun paint(request: PaintRequest): ByteArray? {
        delay(DEMO_WAIT_MILLIS * 2)
        return character()
    }
}

internal class DemoDigests(private val digests: Map<String, WeeklyDigest>, private val world: DemoWorld) : DigestRepository, DigestWriter {
    override suspend fun find(householdId: String, weekId: String): WeeklyDigest? = digests[householdId]
    override suspend fun captionsSince(householdId: String, sinceMillis: Long): List<CaptionEntry> =
        world.captions(householdId).filter { it.capturedAtMillis >= sinceMillis }
    override suspend fun create(householdId: String, weekId: String, digest: WeeklyDigest) = Unit
    override suspend fun write(prompt: String): String? {
        delay(DEMO_WAIT_MILLIS * 2)
        return "A calm week with the same gentle rhythm: mornings in the kitchen, afternoons by the window."
    }
}

internal class MemorySenderName(private var name: String?) : SenderNameStore {
    override fun load(): String? = name
    override fun save(name: String?) {
        this.name = name
    }
}
