package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.KioskMessage

/** A photo shown large closes by itself after this long without a touch (owner, 2026-11-29). */
const val LARGE_PHOTO_TIMEOUT_MILLIS = 30_000L

/** The photo that hangs on the wall ([id]) and the family's [words] for it (null: none, no card). */
data class HungWallPhoto(val id: String, val words: KioskMessage?)

/**
 * The photo that hangs on the wall now, which a tap on the frame shows large, with the
 * family's words for it ([notes], by photo id: [wallNotes]); null while nothing hangs (also
 * while she carries a frame in or out: [WallFrame.hung] is set once she has hung it and
 * cleared when she starts taking it down), and once the family deleted the hung photo (no
 * longer among [wallIds], even before it comes off the wall). Day and night alike: at night
 * the photo still hangs, and its words come with it in the large view, though the room
 * hides them under the clock ([wallWordsFor]).
 */
fun hungWallPhotoFor(frame: WallFrame, wallIds: List<String>, notes: Map<String, KioskMessage>): HungWallPhoto? {
    val hung = frame.hung ?: return null
    if (isWithdrawn(hung, wallIds)) return null
    return HungWallPhoto(id = hung, words = notes[hung])
}

/**
 * The wall photo shown large over Ano's room ([photoId]; null: closed). It opens on a tap on
 * the wall frame while a photo hangs ([open]) and closes on its close button or Back
 * ([closed]; a tap on the photo does not close it, since a tap is part of zooming:
 * [PhotoZoom]), after [LARGE_PHOTO_TIMEOUT_MILLIS] without a touch ([at]), or once its photo
 * no longer hangs ([following]: she starts taking the frame down, or the family deleted it).
 * The timeout never runs while a finger is on it ([held]: a pinch, a pan, a long look) and
 * starts again once the last finger is lifted ([pressed], [released]). Times are on one
 * monotonic clock.
 */
data class LargePhotoViewer(val photoId: String? = null, val lastTouchMillis: Long = 0L, val held: Boolean = false) {

    val isOpen: Boolean get() = photoId != null

    /** When it closes by itself; null while closed or held. */
    val closesAtMillis: Long? get() = if (isOpen && !held) lastTouchMillis + LARGE_PHOTO_TIMEOUT_MILLIS else null

    /** Opens on the photo that hangs now ([hungPhotoId]); nothing opens on an empty wall. */
    fun open(hungPhotoId: String?, nowMillis: Long): LargePhotoViewer =
        hungPhotoId?.let { LargePhotoViewer(photoId = it, lastTouchMillis = nowMillis) } ?: this

    /** A finger goes down on it (the first or another): held until [released]. */
    fun pressed(nowMillis: Long): LargePhotoViewer = if (isOpen) copy(lastTouchMillis = nowMillis, held = true) else this

    /** The last finger is lifted (or the touch is cancelled): the timeout starts from now. */
    fun released(nowMillis: Long): LargePhotoViewer = if (isOpen) copy(lastTouchMillis = nowMillis, held = false) else this

    fun closed(): LargePhotoViewer = LargePhotoViewer()

    /** Closed once [LARGE_PHOTO_TIMEOUT_MILLIS] have passed since the last touch (never while held). */
    fun at(nowMillis: Long): LargePhotoViewer = closesAtMillis?.takeIf { nowMillis >= it }?.let { closed() } ?: this

    /** Closed once its photo is no longer the one that hangs ([hungPhotoId], null: none). */
    fun following(hungPhotoId: String?): LargePhotoViewer = if (isOpen && photoId != hungPhotoId) closed() else this
}
