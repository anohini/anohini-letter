package com.anohini.letter.family

import com.anohini.letter.family.digest.DigestFlow
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.HomeStore
import com.anohini.letter.family.household.PairingRepository
import com.anohini.letter.family.household.PhoneNumberStore
import com.anohini.letter.family.letters.LetterFeed
import com.anohini.letter.family.notices.NoticeFeed
import com.anohini.letter.family.photos.PHOTO_DELETE_TIMEOUT_MILLIS
import com.anohini.letter.family.photos.PhotoEncoder
import com.anohini.letter.family.photos.PhotoRemover
import com.anohini.letter.family.photos.PhotoRepository
import com.anohini.letter.family.photos.PhotoSender
import com.anohini.letter.family.photos.SenderNameStore
import com.anohini.letter.family.session.PairingFlow
import com.anohini.letter.family.session.StartupFlow

/** A broken listener (captions, letters, notices, photos) is re-attached after this long. */
const val FEED_RETRY_DELAY_MILLIS = 30_000L

/** A short confirmation on Home after a send stays this long. */
const val TOAST_MILLIS = 3_500L

/**
 * Every port the family app uses, behind interfaces so the app logic is unit-testable (the
 * debug demo plugs in its own, in memory). Firebase in the app (`MainActivity`).
 */
class FamilyServices(
    val auth: FamilyAuth,
    val pairingRepository: PairingRepository,
    /** The homes on this phone (never in Firestore). */
    val homeStore: HomeStore,
    /** Each home's phone number for "Call" (on this phone only, never in Firestore). */
    val phones: PhoneNumberStore,
    val captions: CaptionFeed,
    val notices: NoticeFeed,
    /** Ano's daily letters. */
    val letters: LetterFeed,
    val photos: PhotoRepository,
    /** Resizes a picked photo (1280 px, JPEG, no metadata) in memory. */
    val encoder: PhotoEncoder,
    val digest: DigestFlow,
    /** The sender's name for the few words with a photo, kept on this phone. */
    val senderName: SenderNameStore,
    /** Ano's illustration and a home's people; null leaves them out (no listener, no cloud call, no People section). */
    val pictures: PictureServices? = null,
    val feedRetryDelayMillis: Long = FEED_RETRY_DELAY_MILLIS,
    val photoDeleteTimeoutMillis: Long = PHOTO_DELETE_TIMEOUT_MILLIS,
    val toastMillis: Long = TOAST_MILLIS
) {
    val startup: StartupFlow
        get() = StartupFlow(auth, pairingRepository, homeStore)

    val pairing: PairingFlow
        get() = PairingFlow(auth, pairingRepository)

    val photoSender: PhotoSender
        get() = PhotoSender(photos)

    val photoRemover: PhotoRemover
        get() = PhotoRemover(photos, timeoutMillis = photoDeleteTimeoutMillis)
}
