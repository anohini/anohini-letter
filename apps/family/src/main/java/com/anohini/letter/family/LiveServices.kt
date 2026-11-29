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
import com.anohini.letter.family.photos.PrefsSenderNameStore
import com.anohini.letter.family.pictures.CharacterFlow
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
        // Ano's illustration: the character from one photo, then a cloud picture per letter.
        pictures = PictureServices(
            repository = pictureRepository,
            character = CharacterFlow(encoder, painter, pictureRepository),
            daily = DailyPictureFlow(pictureRepository, painter)
        )
    )
}
