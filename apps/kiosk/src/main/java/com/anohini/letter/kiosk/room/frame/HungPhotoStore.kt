package com.anohini.letter.kiosk.room.frame

/**
 * Remembers on the device which photo hangs on the wall ([WallFrame.hung]), so that after
 * a restart the same photo is on the wall from the start ([WallFrameRunner]). Holds the
 * photo's id only, never the photo. Call from the main thread.
 */
interface HungPhotoStore {
    /** The photo that hung when the app last ran, or null. */
    fun load(): String?

    /** [photoId] hangs now; null clears it (nothing hangs). */
    fun save(photoId: String?)
}
