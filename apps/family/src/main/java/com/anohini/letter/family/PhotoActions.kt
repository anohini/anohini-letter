package com.anohini.letter.family

import com.anohini.letter.family.photos.PHOTO_REMOVED_TEXT
import com.anohini.letter.family.photos.PHOTO_REMOVE_FAILED_TEXT
import com.anohini.letter.family.photos.PHOTO_REMOVE_PENDING_TEXT
import com.anohini.letter.family.photos.PhotoChoosing
import com.anohini.letter.family.photos.PhotoListing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A home's photos: choosing photos to take them off her frame (in batched writes; calm lines
 * for those that could not be), and taking one photo off from the large viewer. Every change
 * goes through [state].
 */
internal class PhotoActions(
    private val services: FamilyServices,
    private val scope: CoroutineScope,
    private val state: ReadyState,
    private val onFailure: (String, Throwable) -> Unit
) {
    /** "Choose": choosing, none chosen yet. */
    fun choose() = updateChoosing { it.choosing() }

    /** A long-press on a photo: choosing, with that photo chosen. */
    fun chooseWith(photoId: String) = updateChoosing { it.choosingWith(photoId) }

    /** A tap on a photo while choosing. */
    fun toggle(photoId: String) = updateChoosing { it.toggling(photoId) }

    /** "Choose all", or "Choose none" once every photo is chosen. */
    fun chooseAllOrNone(householdId: String) {
        val ids = photoIds(householdId)
        updateChoosing { current -> if (current.within(ids).count >= ids.size) current.choosingNone() else current.choosingAll(ids) }
    }

    /** "Cancel" (or leaving the screen): no longer choosing. */
    fun cancel() = updateChoosing { it.cancelled() }

    /** Asked and agreed: the chosen photos go in batched writes; those that could not be stay chosen. */
    fun takeOff(householdId: String) {
        val ids = photoIds(householdId)
        val removing = state.current?.choosing?.within(ids)?.removing(ids) ?: return
        if (!removing.isRemoving) return
        updateChoosing { removing }
        scope.launch {
            val result = services.photoRemover.remove(removing.removingIds, householdId)
            updateChoosing { it.removed(result) }
        }
    }

    /** "Take it off the frame" on a photo shown large; [onResult] gets the line to show. */
    fun deleteOne(householdId: String, photoId: String, onResult: (String) -> Unit) {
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
            onResult(message)
        }
    }

    private fun photoIds(householdId: String): List<String> =
        PhotoListing(state.current?.feeds?.get(householdId)?.photos.orEmpty()).ids

    private fun updateChoosing(transform: (PhotoChoosing) -> PhotoChoosing) {
        state.update { it.copy(choosing = transform(it.choosing)) }
    }
}
