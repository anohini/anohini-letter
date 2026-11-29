package com.anohini.letter.kiosk.clock

import android.content.Context

private const val PREFS_NAME = "debugClock"
private const val KEY_OFFSET_MINUTES = "offsetMinutes"

/** Debug builds: remembers the debug clock's offset in SharedPreferences ([DebugClockStore]); real time removes it. */
class PrefsDebugClockStore(context: Context) : DebugClockStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): DebugClock =
        decodeDebugClock(if (prefs.contains(KEY_OFFSET_MINUTES)) prefs.getLong(KEY_OFFSET_MINUTES, 0L) else null)

    override fun save(clock: DebugClock) {
        val offset = clock.offsetMinutes
        val editor = prefs.edit()
        if (offset == null) editor.remove(KEY_OFFSET_MINUTES) else editor.putLong(KEY_OFFSET_MINUTES, offset)
        editor.apply()
    }
}
