package com.anohini.letter.kiosk.photos

/** Each photo stays this long before crossfading to the next. */
const val SLIDE_INTERVAL_MILLIS = 30_000L

/** The photo after [currentId], wrapping around; the newest when [currentId] is unknown. */
fun nextPhotoId(ids: List<String>, currentId: String?): String? {
    if (ids.isEmpty()) return null
    val index = ids.indexOf(currentId)
    if (index < 0) return ids.first()
    return ids[(index + 1) % ids.size]
}

/**
 * Which photo to show after the list changed. A newly arrived photo (a new newest
 * entry) is shown right away, so the family's photo appears soon after sending.
 * Otherwise the current photo stays, or the newest is shown if it was removed.
 */
fun photoAfterListChange(previousIds: List<String>, newIds: List<String>, currentId: String?): String? {
    val newest = newIds.firstOrNull() ?: return null
    return when {
        newest !in previousIds -> newest
        currentId != null && currentId in newIds -> currentId
        else -> newest
    }
}
