package com.anohini.letter.family.photos

import com.anohini.letter.family.household.possessive

/**
 * Choosing photos on a home's photos screen to take them off her frame: "Choose" (or a
 * long-press on a photo, which is chosen at once) starts it, a tap chooses a photo or lets it
 * go, "Choose all" / "Choose none", "Cancel" ends it. Taking them off shows progress and
 * changes nothing meanwhile; afterwards choosing ends, or (some could not be taken off) the
 * photos still there stay chosen with a calm line. Immutable. iOS: `PhotoChoosing.swift`.
 */
data class PhotoChoosing(
    val isChoosing: Boolean = false,
    val chosen: Set<String> = emptySet(),
    /** The photos being taken off, in the screen's order; empty when nothing is under way. */
    val removingIds: List<String> = emptyList(),
    /** After taking photos off: what could not be done, or what waits for the connection. */
    val message: String? = null
) {
    val isRemoving: Boolean
        get() = removingIds.isNotEmpty()

    val count: Int
        get() = chosen.size

    /** The red button is on: choosing, at least one chosen, nothing under way. */
    val canTakeOff: Boolean
        get() = isChoosing && chosen.isNotEmpty() && !isRemoving

    fun isChosen(photoId: String): Boolean = photoId in chosen

    /** The chosen photos in the order of [ids] (the screen's, newest first). */
    fun chosenIds(ids: List<String>): List<String> = ids.filter { it in chosen }

    /** "Choose": choosing, none chosen yet. */
    fun choosing(): PhotoChoosing =
        if (isRemoving) this else PhotoChoosing(isChoosing = true, chosen = if (isChoosing) chosen else emptySet())

    /** A long-press on a photo: choosing, with that photo chosen (never let go by it). */
    fun choosingWith(photoId: String): PhotoChoosing =
        if (isRemoving) this else PhotoChoosing(isChoosing = true, chosen = (if (isChoosing) chosen else emptySet()) + photoId)

    /** "Cancel": no longer choosing, none chosen. */
    fun cancelled(): PhotoChoosing = if (isRemoving) this else PhotoChoosing()

    /** A tap on a photo while choosing: chosen, or let go. */
    fun toggling(photoId: String): PhotoChoosing {
        if (!isChoosing || isRemoving) return this
        return PhotoChoosing(isChoosing = true, chosen = if (photoId in chosen) chosen - photoId else chosen + photoId)
    }

    /** "Choose all": every photo of [ids]. */
    fun choosingAll(ids: List<String>): PhotoChoosing =
        if (!isChoosing || isRemoving) this else PhotoChoosing(isChoosing = true, chosen = ids.toSet())

    /** "Choose none". */
    fun choosingNone(): PhotoChoosing = if (!isChoosing || isRemoving) this else PhotoChoosing(isChoosing = true)

    /** Only the photos still on the screen stay chosen (one taken off meanwhile drops out). */
    fun within(ids: List<String>): PhotoChoosing = copy(chosen = chosen intersect ids.toSet())

    /** Asked and agreed: the chosen photos (in the order of [ids]) are being taken off. Ignored unless [canTakeOff]. */
    fun removing(ids: List<String>): PhotoChoosing {
        val removing = chosenIds(ids)
        if (!canTakeOff || removing.isEmpty()) return this
        return PhotoChoosing(isChoosing = true, chosen = chosen, removingIds = removing)
    }

    /** They were taken off (or wait for the connection): choosing ends; those that could not be stay chosen. Ignored unless removing. */
    fun removed(result: PhotoRemoveResult): PhotoChoosing {
        if (!isRemoving) return this
        val message = photoRemoveMessage(result)
        if (result.failed.isEmpty()) return PhotoChoosing(message = message)
        return PhotoChoosing(isChoosing = true, chosen = result.failed.toSet(), message = message)
    }
}

/** "3 chosen". */
fun chosenCountLabel(count: Int): String = "$count chosen"

/** "Choose none" once every photo is chosen, else "Choose all". */
fun chooseAllOrNoneLabel(chosen: Int, total: Int): String = if (total > 0 && chosen >= total) "Choose none" else "Choose all"

private fun photosWord(count: Int): String = if (count == 1) "1 photo" else "$count photos"

/** The red button: "Take 3 photos off Mom's frame" ("Take photos off Mom's frame" with none chosen). */
fun takeOffLabel(count: Int, homeLabel: String): String {
    val what = if (count > 0) photosWord(count) else "photos"
    return "Take $what off ${possessive(homeLabel)} frame"
}

/** The red button while they are being taken off: "Taking 3 photos off...". */
fun takingOffLabel(count: Int): String = "Taking ${photosWord(count)} off..."

/** The dialog's question before taking them off. */
fun takeOffQuestion(count: Int, homeLabel: String): String =
    "Take ${photosWord(count)} off ${possessive(homeLabel)} frame?"

/** The dialog's main button. */
fun takeOffConfirmLabel(count: Int): String = if (count == 1) "Take it off" else "Take them off"

/** Under the red button. */
const val TAKE_OFF_NOTE = "They are deleted for everyone in the family."

/** TalkBack after all were taken off: "3 photos taken off." */
fun takenOffSpoken(count: Int): String = "${photosWord(count)} taken off."
