package com.anohini.letter.kiosk.room.frame

import android.content.Context

private const val PREFS_NAME = "wallFrame"
private const val KEY_HUNG_PHOTO_ID = "hungPhotoId"

/** Remembers the id of the photo on the wall in SharedPreferences ([HungPhotoStore]). */
class PrefsHungPhotoStore(context: Context) : HungPhotoStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(KEY_HUNG_PHOTO_ID, null)?.takeIf { it.isNotBlank() }

    override fun save(photoId: String?) {
        val editor = prefs.edit()
        when (photoId) {
            null -> editor.remove(KEY_HUNG_PHOTO_ID)
            else -> editor.putString(KEY_HUNG_PHOTO_ID, photoId)
        }
        editor.apply()
    }
}
