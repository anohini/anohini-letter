package com.anohini.letter.family.home

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.family.digest.DigestCardState
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.people.PeopleUiState
import com.anohini.letter.family.photos.PhotoListing
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.pictures.PictureUiState
import com.anohini.letter.family.session.timelineErrorMessage

/**
 * Everything the phone keeps live of one home: notes, letters, notices, the photos sent to
 * its frame, its people with their portraits, Ano's pictures and the weekly digest.
 * Immutable: every listener update is a copy. iOS: `HomeFeedState.swift` (the pictures and
 * digest live in its hooks).
 */
data class HomeFeedState(
    /** Newest first. */
    val captions: List<CaptionEntry> = emptyList(),
    /** False until the notes were read once (or could not be). */
    val captionsLoaded: Boolean = false,
    /** The note listener broke: one calm line; the notes already shown stay. */
    val errorMessage: String? = null,
    /** Ano's daily letters, newest day first. */
    val letters: List<DailyLetter> = emptyList(),
    /** False until the letters were read once (or could not be): no placeholder before that. */
    val lettersLoaded: Boolean = false,
    /** Newest first, as kept live; the screens show those from the last 24 hours. */
    val notices: List<AnomalyNotice> = emptyList(),
    /** Every photo sent to the home's frame, newest first. */
    val photos: List<SentPhoto> = emptyList(),
    /** False until the photos were read once (the screen of all photos waits for them). */
    val photosLoaded: Boolean = false,
    /** The home's people and their portraits (Ano's illustrated characters of them). */
    val people: PeopleUiState = PeopleUiState(),
    /** Ano's daily pictures. */
    val pictures: PictureUiState = PictureUiState(),
    val digest: DigestCardState = DigestCardState.Loading
) {
    fun withCaptions(captions: List<CaptionEntry>): HomeFeedState =
        copy(captions = captions, captionsLoaded = true, errorMessage = null)

    /** Keeps the notes already shown; the listener is retried. */
    fun withCaptionError(kind: RemoteErrorKind): HomeFeedState =
        copy(captionsLoaded = true, errorMessage = timelineErrorMessage(kind))

    fun withLetters(letters: List<DailyLetter>): HomeFeedState = copy(letters = letters, lettersLoaded = true)

    /** The letter listener broke: keeps the letters already shown; retried quietly. */
    fun lettersUnavailable(): HomeFeedState = copy(lettersLoaded = true)

    fun withNotices(notices: List<AnomalyNotice>): HomeFeedState = copy(notices = notices)

    fun withPhotos(photos: List<SentPhoto>): HomeFeedState = copy(photos = photos, photosLoaded = true)

    /** The photo on the frame now: the newest the family sent ([PhotoListing.framePhoto]). */
    val latestPhoto: SentPhoto?
        get() = PhotoListing(photos).framePhoto
}
