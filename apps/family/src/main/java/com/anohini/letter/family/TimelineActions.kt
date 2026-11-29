package com.anohini.letter.family

import com.anohini.letter.family.digest.DigestFlow
import com.anohini.letter.family.letters.LetterFeed
import com.anohini.letter.family.notices.NoticeFeed
import com.anohini.letter.family.photos.MAX_PHOTOS_PER_SEND
import com.anohini.letter.family.photos.PHOTO_REMOVED_TEXT
import com.anohini.letter.family.photos.PHOTO_REMOVE_FAILED_TEXT
import com.anohini.letter.family.photos.PHOTO_REMOVE_PENDING_TEXT
import com.anohini.letter.family.photos.PhotoRepository
import com.anohini.letter.family.photos.PhotoSender
import com.anohini.letter.family.photos.SenderNameStore
import com.anohini.letter.family.photos.photoSendMessage
import com.anohini.letter.family.photos.toPhotoNote
import com.anohini.letter.family.photos.trimmedOrNull
import com.anohini.letter.family.photos.withMessage
import com.anohini.letter.family.photos.withName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A photo removal still unconfirmed after this long is reported as pending. */
const val PHOTO_DELETE_TIMEOUT_MILLIS = 15_000L

/** Ports the timeline uses besides the caption feed. */
class TimelineServices(
    val notices: NoticeFeed,
    /** Ano's daily letters. */
    val letters: LetterFeed,
    val photos: PhotoRepository,
    val photoSender: PhotoSender,
    val digest: DigestFlow,
    /** The sender's name for the few words with a photo, kept on this phone. */
    val senderName: SenderNameStore,
    val photoDeleteTimeoutMillis: Long = PHOTO_DELETE_TIMEOUT_MILLIS,
    /** Ano's illustration; null leaves the pictures out (no listener, no cloud call). */
    val pictures: PictureServices? = null
)

/**
 * User actions on the timeline screen: the few words and the name typed for photos,
 * sending and removing photos, and the weekly digest. Every change goes through
 * [update], so state stays immutable.
 */
internal class TimelineActions(
    private val services: TimelineServices,
    private val scope: CoroutineScope,
    private val current: () -> FamilyUiState.Timeline?,
    private val update: (String, (FamilyUiState.Timeline) -> FamilyUiState.Timeline) -> Unit,
    private val onFailure: (String, Throwable) -> Unit
) {

    fun changePhotoMessage(raw: String) {
        val householdId = current()?.householdId ?: return
        update(householdId) { it.copy(photoNote = it.photoNote.withMessage(raw)) }
    }

    fun changePhotoName(raw: String) {
        val householdId = current()?.householdId ?: return
        update(householdId) { it.copy(photoNote = it.photoNote.withName(raw)) }
    }

    /**
     * Sends the picked photos with the typed words, if any (the same words on each). The
     * message is cleared for the next photos; the name is remembered on the phone.
     */
    fun sendPhotos(uris: List<String>) {
        val timeline = current() ?: return
        if (uris.isEmpty() || timeline.photoSend.isSending) return
        val householdId = timeline.householdId
        val note = timeline.photoNote.toPhotoNote()
        services.senderName.save(trimmedOrNull(timeline.photoNote.name))
        update(householdId) {
            it.copy(
                photoSend = it.photoSend.started(minOf(uris.size, MAX_PHOTOS_PER_SEND)),
                photoNote = it.photoNote.copy(message = "")
            )
        }
        scope.launch {
            val report = services.photoSender.send(householdId, uris, note) { done, total ->
                update(householdId) { it.copy(photoSend = it.photoSend.progressed(done, total)) }
            }
            update(householdId) { it.copy(photoSend = it.photoSend.finished(photoSendMessage(report))) }
        }
    }

    fun deletePhoto(photoId: String) {
        val householdId = current()?.householdId ?: return
        scope.launch {
            val message = try {
                withTimeoutOrNull(services.photoDeleteTimeoutMillis) {
                    services.photos.delete(householdId, photoId)
                    PHOTO_REMOVED_TEXT
                } ?: PHOTO_REMOVE_PENDING_TEXT
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("Photo delete failed", e)
                PHOTO_REMOVE_FAILED_TEXT
            }
            update(householdId) { it.copy(photoSend = it.photoSend.copy(message = message)) }
        }
    }

    suspend fun loadDigest(householdId: String) {
        update(householdId) { it.copy(digest = DigestCardState.Loading) }
        val card = services.digest.load(householdId).toLoadedCard()
        update(householdId) { it.copy(digest = card) }
    }

    fun retryDigest() {
        val timeline = current() ?: return
        if (timeline.digest !is DigestCardState.LoadFailed) return
        scope.launch { loadDigest(timeline.householdId) }
    }

    fun writeDigest() {
        val timeline = current() ?: return
        if (timeline.digest !is DigestCardState.CanWrite) return
        val householdId = timeline.householdId
        update(householdId) { it.copy(digest = DigestCardState.Writing) }
        scope.launch {
            val card = services.digest.write(householdId).toWrittenCard()
            update(householdId) { it.copy(digest = card) }
        }
    }
}
