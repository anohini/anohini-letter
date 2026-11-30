/// Collection and field names shared with `firebase/firestore.rules`, the kiosks and the
/// Android family app (`FirestorePaths.kt`). The family app must read and write exactly
/// these, or the rules deny it.
public enum FirestorePaths {
    public static let households = "households"
    public static let members = "members"
    public static let captions = "captions"
    public static let photos = "photos"
    public static let notices = "notices"
    public static let digests = "digests"
    public static let letters = "letters"
    public static let pairingCodes = "pairingCodes"
    /// `households/{id}/people/{personId}`: a registered person of the home (name, face photo).
    public static let people = "people"
    /// `households/{id}/portraits/{personId}`: Ano's portrait of that person, the same ID.
    public static let portraits = "portraits"
    /// `households/{id}/illustrations/{yyyy-MM-dd}`: Ano's picture of a letter's day.
    public static let illustrations = "illustrations"
    /// `households/{id}.kioskUid`: the household's kiosk (the members may read it).
    public static let kioskUid = "kioskUid"

    public static let role = "role"
    public static let joinedAt = "joinedAt"
    public static let code = "code"
    public static let householdId = "householdId"
    public static let expiresAt = "expiresAt"

    public static let roleFamily = "family"
}

/// Field names of `households/{id}/captions/{captionId}`, written by the kiosk.
public enum CaptionFields {
    public static let text = "text"
    public static let source = "source"
    public static let capturedAt = "capturedAt"
}

/// Field names of `households/{id}/photos/{photoId}`, written by family members.
public enum PhotoFields {
    public static let jpeg = "jpeg"
    public static let width = "width"
    public static let height = "height"
    public static let addedAt = "addedAt"
    public static let addedBy = "addedBy"
    /// Optional: a few words with the photo (1-80 characters).
    public static let note = "note"
    /// Optional, only with `note`: the name the sender typed (1-20 characters).
    public static let from = "from"
}

/// Field names of `households/{id}/notices/{noticeId}`, written by the kiosk.
public enum NoticeFields {
    public static let kind = "kind"
    public static let message = "message"
    public static let detectedAt = "detectedAt"
}

/// Field names of `households/{id}/letters/{yyyy-MM-dd}`, written by the kiosk.
public enum LetterFields {
    public static let text = "text"
    /// yyyy-MM-dd, the day the letter is about (the document ID too).
    public static let day = "day"
    public static let writtenAt = "writtenAt"
    public static let sentAt = "sentAt"
    /// Her first movement the morning the letter went out.
    public static let upAt = "upAt"
    public static let source = "source"
    /// Optional: null or {place, activity, objects (0-3), timeOfDay, people (0-3, optional)}.
    public static let scene = "scene"
}
