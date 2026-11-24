package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.KioskMessage
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.room.RoomPhase

/**
 * The family's few words on the felt card under the room clock, or null for no card:
 * the note of the photo that hangs on the wall ([WallFrame.hung]: set when she has hung
 * it, after `r18c-to-r19`; cleared when she starts taking it down, `r19-to-r18c`). None
 * while she carries a frame, none once the family deleted the hung photo (it is no longer
 * among [wallIds], even before it comes off the wall), and none at night; in the morning
 * the words come back if the same photo still hangs.
 *
 * [notes]: the words by photo id ([wallNotes]).
 */
fun wallWordsFor(frame: WallFrame, phase: RoomPhase, wallIds: List<String>, notes: Map<String, KioskMessage>): KioskMessage? {
    val hung = frame.hung ?: return null
    if (phase == RoomPhase.NIGHT || isWithdrawn(hung, wallIds)) return null
    return notes[hung]
}

/**
 * The words of each photo the family wrote a note for, by id ([HomePhoto.note], with
 * [HomePhoto.from] when they gave a name). Debug builds: a [sample] is the note of every
 * wall picture in [wallIds] without words of its own (the placeholders too), so the card
 * can be shown without the family app.
 */
fun wallNotes(photos: List<HomePhoto>, wallIds: List<String>, sample: KioskMessage?): Map<String, KioskMessage> {
    val written = photos.mapNotNull { photo -> photo.note?.let { photo.id to KioskMessage(from = photo.from, text = it) } }.toMap()
    val sampled = sample?.let { message -> wallIds.associateWith { message } } ?: emptyMap()
    return sampled + written
}
