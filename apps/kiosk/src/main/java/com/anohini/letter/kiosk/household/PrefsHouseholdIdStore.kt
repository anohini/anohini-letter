package com.anohini.letter.kiosk.household

import android.content.Context

private const val PREFS_NAME = "household"
private const val KEY_KIOSK_UID = "kioskUid"
private const val KEY_HOUSEHOLD_ID = "householdId"

/** Remembers this kiosk's household (and the uid that owns it) in SharedPreferences. */
class PrefsHouseholdIdStore(context: Context) : HouseholdIdStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): StoredHousehold? {
        val uid = prefs.getString(KEY_KIOSK_UID, null) ?: return null
        val householdId = prefs.getString(KEY_HOUSEHOLD_ID, null) ?: return null
        return StoredHousehold(kioskUid = uid, householdId = householdId)
    }

    override fun save(household: StoredHousehold) {
        prefs.edit()
            .putString(KEY_KIOSK_UID, household.kioskUid)
            .putString(KEY_HOUSEHOLD_ID, household.householdId)
            .apply()
    }
}
