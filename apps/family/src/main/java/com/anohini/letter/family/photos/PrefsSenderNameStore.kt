package com.anohini.letter.family.photos

import android.content.Context

private const val PREFS_NAME = "photo_sender"
private const val KEY_NAME = "name"

/**
 * Remembers the name typed under "Send a photo" in SharedPreferences, on this phone only
 * (apart from the household, so leaving a household keeps it).
 */
class PrefsSenderNameStore(context: Context) : SenderNameStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): String? = trimmedOrNull(prefs.getString(KEY_NAME, null))

    override fun save(name: String?) {
        val editor = prefs.edit()
        if (name == null) editor.remove(KEY_NAME) else editor.putString(KEY_NAME, name)
        editor.apply()
    }
}
