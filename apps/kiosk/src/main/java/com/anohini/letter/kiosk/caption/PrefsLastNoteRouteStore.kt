package com.anohini.letter.kiosk.caption

import android.content.Context

private const val PREFS_NAME = "lastNote"
private const val KEY_SOURCE = "source"
private const val KEY_AT_MILLIS = "atMillis"

/** Remembers the last note's route and time in SharedPreferences ([LastNoteRouteStore]). */
class PrefsLastNoteRouteStore(context: Context) : LastNoteRouteStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): WrittenNoteRoute? =
        decodeWrittenRoute(
            sourceName = prefs.getString(KEY_SOURCE, null),
            atMillis = if (prefs.contains(KEY_AT_MILLIS)) prefs.getLong(KEY_AT_MILLIS, 0L) else null
        )

    override fun save(route: WrittenNoteRoute) {
        prefs.edit()
            .putString(KEY_SOURCE, route.source.name)
            .putLong(KEY_AT_MILLIS, route.atMillis)
            .apply()
    }
}
