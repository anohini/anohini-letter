package com.anohini.letter.kiosk.household

/** Collection and field names shared with `firebase/firestore.rules`. */
object FirestorePaths {
    const val HOUSEHOLDS = "households"
    const val MEMBERS = "members"
    const val CAPTIONS = "captions"
    const val PAIRING_CODES = "pairingCodes"
    const val NOTICES = "notices"
    const val PHOTOS = "photos"
    const val LETTERS = "letters"
    /** The home's people: one shared list (`people/{personId}`). */
    const val PEOPLE = "people"

    /** One portrait per person, under the person's id. */
    const val PORTRAITS = "portraits"

    const val KIOSK_UID = "kioskUid"
    const val CREATED_AT = "createdAt"
    const val ROLE = "role"
    const val JOINED_AT = "joinedAt"
    const val HOUSEHOLD_ID = "householdId"
    const val CREATED_BY = "createdBy"
    const val EXPIRES_AT = "expiresAt"

    const val ROLE_KIOSK = "kiosk"
    const val ROLE_FAMILY = "family"
}
