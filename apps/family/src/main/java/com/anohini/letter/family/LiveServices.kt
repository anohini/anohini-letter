package com.anohini.letter.family

import android.content.Context
import com.anohini.letter.family.digest.DigestFlow
import com.anohini.letter.family.digest.FirestoreDigestRepository
import com.anohini.letter.family.digest.GeminiDigestWriter
import com.anohini.letter.family.household.DataStoreStorage
import com.anohini.letter.family.household.FirebaseFamilyAuth
import com.anohini.letter.family.household.FirestorePairingRepository
import com.anohini.letter.family.household.KeyValueHomeStore
import com.anohini.letter.family.household.KeyValuePhoneNumberStore
import com.anohini.letter.family.household.LegacyHouseholdStorage
import com.anohini.letter.family.letters.FirestoreLetterFeed
import com.anohini.letter.family.notices.FirestoreNoticeFeed
import com.anohini.letter.family.photos.AndroidPhotoEncoder
import com.anohini.letter.family.photos.FirestorePhotoRepository
import com.anohini.letter.family.people.FirestorePeopleRepository
import com.anohini.letter.family.people.MAX_FACE_EDGE_PX
import com.anohini.letter.family.people.MAX_FACE_JPEG_BYTES
import com.anohini.letter.family.people.PeopleFlow
import com.anohini.letter.family.photos.PrefsSenderNameStore
import com.anohini.letter.family.pictures.BundledStyleReference
import com.anohini.letter.family.pictures.DailyPictureFlow
import com.anohini.letter.family.pictures.FirestorePictureRepository
import com.anohini.letter.family.pictures.GeminiPicturePainter
import com.anohini.letter.family.timeline.FirestoreCaptionFeed

/**
 * The app's ports on Firebase (Auth, Firestore, AI Logic behind App Check). The homes and
 * their phone numbers stay in this phone's DataStore, never in Firestore.
 */
fun liveServices(context: Context): FamilyServices {
    val app = context.applicationContext
    val auth = FirebaseFamilyAuth()
    val local = DataStoreStorage(app)
    val photos = FirestorePhotoRepository(auth)
    val encoder = AndroidPhotoEncoder(app)
    val pictureRepository = FirestorePictureRepository(auth)
    val peopleRepository = FirestorePeopleRepository(auth)
    // A person's face photo: smaller than a photo for the frame, to fit its one field.
    val faceEncoder = AndroidPhotoEncoder(app, maxEdge = MAX_FACE_EDGE_PX, limitBytes = MAX_FACE_JPEG_BYTES)
    val painter = GeminiPicturePainter()
    return FamilyServices(
        auth = auth,
        pairingRepository = FirestorePairingRepository(),
        homeStore = KeyValueHomeStore(local, LegacyHouseholdStorage(app)),
        phones = KeyValuePhoneNumberStore(local),
        captions = FirestoreCaptionFeed(),
        notices = FirestoreNoticeFeed(),
        letters = FirestoreLetterFeed(),
        photos = photos,
        encoder = encoder,
        digest = DigestFlow(FirestoreDigestRepository(auth), GeminiDigestWriter()),
        senderName = PrefsSenderNameStore(app),
        // Ano's illustration: each person's portrait from their face photo, then a cloud picture per letter.
        pictures = PictureServices(
            repository = pictureRepository,
            peopleRepository = peopleRepository,
            // The one style-reference drawing, sent first with every portrait (shared/core, read once).
            people = PeopleFlow(peopleRepository, faceEncoder, painter, BundledStyleReference(app)),
            daily = DailyPictureFlow(pictureRepository, painter)
        )
    )
}
