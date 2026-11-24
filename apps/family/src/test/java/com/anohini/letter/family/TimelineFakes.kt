package com.anohini.letter.family

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.family.digest.DigestFlow
import com.anohini.letter.family.digest.FakeDigestRepository
import com.anohini.letter.family.digest.FakeDigestWriter
import com.anohini.letter.family.notices.NoticeFeed
import com.anohini.letter.family.photos.FakePhotoEncoder
import com.anohini.letter.family.photos.FakePhotoRepository
import com.anohini.letter.family.photos.FakeSenderNameStore
import com.anohini.letter.family.photos.PhotoSender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.time.LocalDateTime
import java.time.ZoneId

val TEST_ZONE: ZoneId = ZoneId.of("Asia/Tokyo")

/** Wednesday 2026-11-18 12:00 in Tokyo (ISO week 2026-W47). */
val TEST_NOW: Long = LocalDateTime.of(2026, 11, 18, 12, 0).atZone(TEST_ZONE).toInstant().toEpochMilli()

class FakeNoticeFeed : NoticeFeed {
    val flow = MutableSharedFlow<List<AnomalyNotice>>(replay = 1)
    var subscriptions = 0

    override fun notices(householdId: String): Flow<List<AnomalyNotice>> {
        subscriptions++
        return flow
    }
}

/** All timeline ports as fakes, with handles for the tests. */
class FakeServices(now: Long = TEST_NOW) {
    val notices = FakeNoticeFeed()
    val photos = FakePhotoRepository()
    val encoder = FakePhotoEncoder()
    val digestRepository = FakeDigestRepository()
    val writer = FakeDigestWriter()
    val senderName = FakeSenderNameStore()
    val services = TimelineServices(
        notices = notices,
        photos = photos,
        photoSender = PhotoSender(encoder, photos, uploadTimeoutMillis = 1_000L),
        digest = DigestFlow(digestRepository, writer, clock = { now }, zone = { TEST_ZONE }),
        senderName = senderName,
        photoDeleteTimeoutMillis = 1_000L
    )
}

fun fakeServices(): FakeServices = FakeServices()
