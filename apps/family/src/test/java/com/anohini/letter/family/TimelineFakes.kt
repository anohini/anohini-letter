package com.anohini.letter.family

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.family.digest.DigestFlow
import com.anohini.letter.family.digest.FakeDigestRepository
import com.anohini.letter.family.digest.FakeDigestWriter
import com.anohini.letter.family.household.KeyValuePhoneNumberStore
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterFeed
import com.anohini.letter.family.notices.NoticeFeed
import com.anohini.letter.family.people.FakeFaceEncoder
import com.anohini.letter.family.people.FakePeopleRepository
import com.anohini.letter.family.people.PeopleFlow
import com.anohini.letter.family.photos.FakePhotoEncoder
import com.anohini.letter.family.photos.FakePhotoRepository
import com.anohini.letter.family.photos.FakeSenderNameStore
import com.anohini.letter.family.pictures.DailyPictureFlow
import com.anohini.letter.family.pictures.FakePicturePainter
import com.anohini.letter.family.pictures.FakeStyleReference
import com.anohini.letter.family.pictures.FakePictureRepository
import com.anohini.letter.family.session.FakeAuth
import com.anohini.letter.family.session.FakeCaptionFeed
import com.anohini.letter.family.session.FakePairingRepository
import com.anohini.letter.family.session.MemoryHomeStore
import com.anohini.letter.family.session.MemoryStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import java.time.LocalDateTime
import java.time.ZoneId

val TEST_ZONE: ZoneId = ZoneId.of("Asia/Tokyo")

/** Wednesday 2026-11-18 12:00 in Tokyo (ISO week 2026-W47). */
val TEST_NOW: Long = LocalDateTime.of(2026, 11, 18, 12, 0).atZone(TEST_ZONE).toInstant().toEpochMilli()

/** Live notices per household (one flow each, made on first use). */
class FakeNoticeFeed : NoticeFeed {
    private val flows = mutableMapOf<String, MutableSharedFlow<List<AnomalyNotice>>>()

    fun flowFor(householdId: String): MutableSharedFlow<List<AnomalyNotice>> = flows.getOrPut(householdId) { MutableSharedFlow(replay = 1) }

    override fun notices(householdId: String): Flow<List<AnomalyNotice>> = flowFor(householdId)
}

/** Live letters per household; the first subscription fails with [firstFailure], if set. */
class FakeLetterFeed : LetterFeed {
    private val flows = mutableMapOf<String, MutableSharedFlow<List<DailyLetter>>>()
    var subscriptions = 0
    var firstFailure: Exception? = null

    fun flowFor(householdId: String): MutableSharedFlow<List<DailyLetter>> = flows.getOrPut(householdId) { MutableSharedFlow(replay = 1) }

    override fun letters(householdId: String): Flow<List<DailyLetter>> {
        subscriptions++
        val error = firstFailure?.takeIf { subscriptions == 1 } ?: return flowFor(householdId)
        return flow { throw error }
    }
}

/** Every port of the app as fakes, with handles for the tests. */
class FakeServices(now: Long = TEST_NOW) {
    val auth = FakeAuth()
    val pairing = FakePairingRepository()
    val homeStore = MemoryHomeStore()
    val phoneStorage = MemoryStorage()
    val captions = FakeCaptionFeed()
    val notices = FakeNoticeFeed()
    val letters = FakeLetterFeed()
    val photos = FakePhotoRepository()
    val encoder = FakePhotoEncoder()
    val digestRepository = FakeDigestRepository()
    val writer = FakeDigestWriter()
    val senderName = FakeSenderNameStore()
    val pictureRepository = FakePictureRepository()
    val peopleRepository = FakePeopleRepository()
    val faceEncoder = FakeFaceEncoder()
    val painter = FakePicturePainter()
    val style = FakeStyleReference()
    private val clock = { now }

    /** The services; [pictures] adds Ano's pictures and the home's people (the People section, the drawings). */
    fun services(pictures: Boolean = true): FamilyServices = FamilyServices(
        auth = auth,
        pairingRepository = pairing,
        homeStore = homeStore,
        phones = KeyValuePhoneNumberStore(phoneStorage),
        captions = captions,
        notices = notices,
        letters = letters,
        photos = photos,
        encoder = encoder,
        digest = DigestFlow(digestRepository, writer, clock = clock, zone = { TEST_ZONE }),
        senderName = senderName,
        pictures = if (pictures) {
            PictureServices(
                pictureRepository,
                peopleRepository,
                PeopleFlow(peopleRepository, faceEncoder, painter, style),
                DailyPictureFlow(pictureRepository, painter)
            )
        } else {
            null
        },
        feedRetryDelayMillis = 1_000L,
        photoDeleteTimeoutMillis = 1_000L,
        toastMillis = 1_000L
    )
}
