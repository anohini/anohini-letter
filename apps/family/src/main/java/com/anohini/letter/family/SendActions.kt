package com.anohini.letter.family

import com.anohini.letter.family.photos.SendForm
import com.anohini.letter.family.photos.SendTargets
import com.anohini.letter.family.photos.clearingMessage
import com.anohini.letter.family.photos.preparePhoto
import com.anohini.letter.family.photos.toPhotoNote
import com.anohini.letter.family.photos.trimmedOrNull
import com.anohini.letter.family.photos.withMessage
import com.anohini.letter.family.photos.withName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * The sending screen: the homes chosen, one photo picked and resized right away (1280 px,
 * JPEG, no metadata; held in memory only, never written to disk), the few words and the
 * sender's name, and "Send", the only thing that uploads. After a send that reached every
 * home the screen closes with a short line on Home; a home that was missed keeps the photo
 * here, with only that home chosen. Every change goes through [state].
 */
internal class SendActions(
    private val services: FamilyServices,
    private val scope: CoroutineScope,
    private val state: ReadyState,
    private val onSent: (confirmation: String) -> Unit
) {
    private var prepareJob: Job? = null

    /** Send; from a home's photos with that home chosen already. */
    fun open(choosing: String? = null) {
        state.update {
            it.copy(screens = it.screens.sending(true, choosing), send = SendForm(SendTargets.start(it.homes, choosing)))
        }
    }

    /** Back to Home: the photo held in memory is dropped. */
    fun close() {
        prepareJob?.cancel()
        state.update { it.copy(screens = it.screens.sending(false), send = null) }
    }

    fun toggle(householdId: String) = updateForm { it.toggling(householdId) }

    fun clearPhoto() {
        prepareJob?.cancel()
        updateForm { it.clearingPhoto() }
    }

    /** The few words for the next photo (one line, at most 80 characters). */
    fun changeMessage(raw: String) = state.update { it.copy(photoNote = it.photoNote.withMessage(raw)) }

    /** The sender's name for those words (at most 20 characters), remembered on the phone once sent. */
    fun changeName(raw: String) = state.update { it.copy(photoNote = it.photoNote.withName(raw)) }

    /** A photo picked (a content URI): read and resized right away, in memory only; nothing is uploaded. */
    fun pick(uri: String) {
        val form = state.current?.send ?: return
        val picking = form.picking()
        if (picking.pick == form.pick) return
        updateForm { picking }
        prepareJob = scope.launch {
            val preparation = preparePhoto(uri, services.encoder)
            updateForm { it.prepared(preparation, picking.pick, UUID.randomUUID().toString()) }
        }
    }

    /** Sends the chosen photo with the typed words, if any, to every chosen home. */
    fun send() {
        val ready = state.current ?: return
        val form = ready.send?.within(ready.homes) ?: return
        val chosen = form.photo ?: return
        if (!form.canSend) return
        val sending = form.sending()
        updateForm { sending }
        scope.launch {
            services.senderName.save(trimmedOrNull(ready.photoNote.name))
            val result = services.photoSender.send(chosen.photo, sending.targets.chosenIds, ready.photoNote.toPhotoNote())
            val after = sending.sent(result)
            if (result.failed.isEmpty()) {
                state.update { it.copy(photoNote = it.photoNote.clearingMessage(), send = null, screens = it.screens.sending(false)) }
                after.message?.let(onSent)
            } else {
                updateForm { after }
            }
        }
    }

    private fun updateForm(transform: (SendForm) -> SendForm) {
        state.update { ready -> ready.send?.let { ready.copy(send = transform(it)) } ?: ready }
    }
}
