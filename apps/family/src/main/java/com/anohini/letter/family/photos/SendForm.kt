package com.anohini.letter.family.photos

import com.anohini.letter.family.household.HomeList

/** The photo chosen on the sending screen: resized right after it was picked, held in memory only. */
data class ChosenPhoto(val id: String, val photo: EncodedPhoto)

/**
 * The sending screen as steps (owner, 2026-11-29: "separate choosing the picture from sending
 * it"): a photo is chosen and shown first, the homes are chosen, and only "Send" sends it.
 * After a send that reached every home (or left it to the offline queue) the form starts over
 * with a short confirmation; a home that was missed keeps the photo, with only that home
 * chosen, to try again. Nothing changes while sending. Immutable. iOS: `SendForm.swift`.
 */
class SendForm private constructor(
    val photo: ChosenPhoto?,
    /** The latest picked photo is being read and resized. */
    val isPreparing: Boolean,
    val isSending: Boolean,
    val targets: SendTargets,
    /** The confirmation, or why a photo cannot be sent. */
    val message: String?,
    /** Counts the picks: a slower earlier pick that finishes after a later one is ignored. */
    val pick: Int,
    /** The homes chosen when the screen opened, for starting over. */
    private val start: SendTargets
) {
    constructor(targets: SendTargets) : this(null, false, false, targets, null, 0, targets)

    /** A photo is ready, a home is chosen, and nothing is under way. */
    val canSend: Boolean
        get() = photo != null && !isPreparing && !isSending && targets.canSend

    private fun copy(
        photo: ChosenPhoto? = this.photo,
        isPreparing: Boolean = this.isPreparing,
        isSending: Boolean = this.isSending,
        targets: SendTargets = this.targets,
        message: String? = this.message,
        pick: Int = this.pick,
        start: SendTargets = this.start
    ): SendForm = SendForm(photo, isPreparing, isSending, targets, message, pick, start)

    /** A photo was picked ("Choose a photo" or "Change"): read and resized next; the photo shown so far stays until then. */
    fun picking(): SendForm = if (isSending) this else copy(isPreparing = true, message = null, pick = pick + 1)

    /** The photo of [pick] is resized (shown as [id]), or cannot be sent (the one before stays). Only the latest pick counts. */
    fun prepared(preparation: PhotoPreparation, pick: Int, id: String): SendForm {
        if (!isPreparing || pick != this.pick) return this
        return when (preparation) {
            is PhotoPreparation.Ready -> copy(photo = ChosenPhoto(id, preparation.photo), isPreparing = false, message = null)
            is PhotoPreparation.Failed -> copy(isPreparing = false, message = photoPrepareMessage(preparation.error))
        }
    }

    /** The cross: no photo (a pick still being prepared is dropped too). */
    fun clearingPhoto(): SendForm =
        if (isSending) this else copy(photo = null, isPreparing = false, message = null, pick = pick + 1)

    /** A home tile tapped. */
    fun toggling(householdId: String): SendForm = if (isSending) this else copy(targets = targets.toggling(householdId))

    /** The homes still on the phone (one removed meanwhile is dropped). */
    fun within(list: HomeList): SendForm = copy(targets = targets.within(list), start = start.within(list))

    /** "Send" tapped: ignored unless [canSend]. */
    fun sending(): SendForm = if (!canSend) this else copy(isPreparing = false, isSending = true, message = null)

    /** The send finished: start over with the confirmation, or (a home was missed) keep the photo with only the missed homes chosen. */
    fun sent(result: PhotoSendResult): SendForm {
        if (!isSending) return this
        val message = photoSendMessage(result, targets.homes)
        if (result.failed.isEmpty()) {
            return copy(photo = null, isPreparing = false, isSending = false, targets = start, message = message)
        }
        return copy(isPreparing = false, isSending = false, targets = targets.keepingChosen(result.failed), message = message)
    }

    override fun equals(other: Any?): Boolean =
        other is SendForm && other.photo == photo && other.isPreparing == isPreparing && other.isSending == isSending &&
            other.targets == targets && other.message == message && other.pick == pick && other.start == start

    override fun hashCode(): Int = listOf(photo, isPreparing, isSending, targets, message, pick, start).hashCode()
}
