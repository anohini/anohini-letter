package com.anohini.letter.family.household

import android.content.Context

private const val PREFS_NAME = "household"
private const val KEY_FAMILY_UID = "familyUid"
private const val KEY_HOUSEHOLD_ID = "householdId"

/** Remembers the joined household (and the uid that joined it) in SharedPreferences. */
class PrefsFamilyHouseholdStore(context: Context) : FamilyHouseholdStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(uid: String): String? {
        val storedUid = prefs.getString(KEY_FAMILY_UID, null) ?: return null
        if (storedUid != uid) return null
        return prefs.getString(KEY_HOUSEHOLD_ID, null)
    }

    override fun save(uid: String, householdId: String) {
        prefs.edit()
            .putString(KEY_FAMILY_UID, uid)
            .putString(KEY_HOUSEHOLD_ID, householdId)
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }
}
