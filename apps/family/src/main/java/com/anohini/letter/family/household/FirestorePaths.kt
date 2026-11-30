package com.anohini.letter.family.household

/** Collection and field names shared with `firebase/firestore.rules` and the kiosk. */
object FirestorePaths {
    const val HOUSEHOLDS = "households"
    const val MEMBERS = "members"
    const val CAPTIONS = "captions"
    const val PHOTOS = "photos"
    const val NOTICES = "notices"
    const val DIGESTS = "digests"
    const val LETTERS = "letters"
    const val PAIRING_CODES = "pairingCodes"
    /** `households/{id}/people/{personId}`: a person of the home, with the face photo they agreed to. */
    const val PEOPLE = "people"
    /** `households/{id}/portraits/{personId}`: Ano's illustrated character of that person. */
    const val PORTRAITS = "portraits"
    /** `households/{id}/illustrations/{yyyy-MM-dd}`: Ano's picture of a letter's day. */
    const val ILLUSTRATIONS = "illustrations"

    const val ROLE = "role"
    const val JOINED_AT = "joinedAt"
    const val CODE = "code"
    const val HOUSEHOLD_ID = "householdId"
    const val EXPIRES_AT = "expiresAt"

    const val ROLE_FAMILY = "family"

    /** On `households/{id}`: the uid of the home's terminal. */
    const val KIOSK_UID = "kioskUid"
}

/** Field names of `households/{id}/captions/{captionId}`, written by the kiosk. */
object CaptionFields {
    const val TEXT = "text"
    const val SOURCE = "source"
    const val CAPTURED_AT = "capturedAt"
}

/** Field names of `households/{id}/photos/{photoId}`, written by family members. */
object PhotoFields {
    const val JPEG = "jpeg"
    const val WIDTH = "width"
    const val HEIGHT = "height"
    const val ADDED_AT = "addedAt"
    const val ADDED_BY = "addedBy"

    /** Optional: a few words with the photo (1-80 characters). */
    const val NOTE = "note"

    /** Optional, only with [NOTE]: the name the sender typed (1-20 characters). */
    const val FROM = "from"
}

/** Field names of `households/{id}/notices/{noticeId}`, written by the kiosk. */
object NoticeFields {
    const val KIND = "kind"
    const val MESSAGE = "message"
    const val DETECTED_AT = "detectedAt"
}

/** Field names of `households/{id}/letters/{yyyy-MM-dd}`, written by the kiosk (Ano's daily letter). */
object LetterFields {
    const val TEXT = "text"
    /** yyyy-MM-dd, the day the letter is about (the document ID too). */
    const val DAY = "day"
    const val WRITTEN_AT = "writtenAt"
    const val SENT_AT = "sentAt"
    /** Her first movement the morning the letter went out. */
    const val UP_AT = "upAt"
    const val SOURCE = "source"
    /**
     * Optional: null or {place, activity, objects (0-3), timeOfDay, people? (0-3 registered
     * names)}, written on the kiosk from the letter.
     */
    const val SCENE = "scene"
}

/** Field names of `households/{id}/people/{personId}`, written by family members or the home's terminal. */
object PersonFields {
    /** 1-20 characters, as typed; may not change on update. */
    const val NAME = "name"
    /** Base64 JPEG, at most 300,000 characters: the photo the person agreed to. */
    const val FACE = "face"
    const val ADDED_AT = "addedAt"
    const val ADDED_BY = "addedBy"
    /** Always true: the person agreed to the photo being shared and drawn. */
    const val CONSENT = "consent"
}

/** Field names of `households/{id}/portraits/{personId}`, written by family members or the home's terminal. */
object PortraitFields {
    /** Base64 JPEG, at most 900,000 characters (the drawing, 1:1). */
    const val IMAGE = "image"
    const val CREATED_AT = "createdAt"
    const val CREATED_BY = "createdBy"
    /** The image model that drew it, 1-100 characters. */
    const val MODEL = "model"
}

/** Field names of `households/{id}/illustrations/{yyyy-MM-dd}`, written by family members (first writer wins). */
object IllustrationFields {
    /** Base64 JPEG, at most 900,000 characters. */
    const val IMAGE = "image"
    /** yyyy-MM-dd, equal to the document ID. */
    const val DAY = "day"
    const val CREATED_AT = "createdAt"
    const val CREATED_BY = "createdBy"
    const val SOURCE = "source"
    /** The image model that drew it. */
    const val MODEL = "model"

    /** The only value the rules accept: the picture is always drawn in the cloud. */
    const val SOURCE_IN_CLOUD = "IN_CLOUD"
}

/** Field names of `households/{id}/digests/{weekId}`, written by family members. */
object DigestFields {
    const val SUMMARY = "summary"
    const val WEEK_START = "weekStart"
    const val CAPTION_COUNT = "captionCount"
    const val SOURCE = "source"
    const val CREATED_AT = "createdAt"
    const val CREATED_BY = "createdBy"

    /** The only value the rules accept: the digest is always written in the cloud. */
    const val SOURCE_IN_CLOUD = "IN_CLOUD"
}
