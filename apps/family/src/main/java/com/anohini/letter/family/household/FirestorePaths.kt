package com.anohini.letter.family.household

/** Collection and field names shared with `firebase/firestore.rules` and the kiosk. */
object FirestorePaths {
    const val HOUSEHOLDS = "households"
    const val MEMBERS = "members"
    const val CAPTIONS = "captions"
    const val PAIRING_CODES = "pairingCodes"

    const val ROLE = "role"
    const val JOINED_AT = "joinedAt"
    const val CODE = "code"
    const val HOUSEHOLD_ID = "householdId"
    const val EXPIRES_AT = "expiresAt"

    const val ROLE_FAMILY = "family"
}

/** Field names of `households/{id}/captions/{captionId}`, written by the kiosk. */
object CaptionFields {
    const val TEXT = "text"
    const val SOURCE = "source"
    const val CAPTURED_AT = "capturedAt"
}
