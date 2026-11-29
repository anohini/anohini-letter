/// Collection and field names shared with `firebase/firestore.rules` and the Android
/// apps (`FirestorePaths.kt`, `CaptionDocument.kt`). Both kiosks must write exactly
/// these, or the Android family app cannot pair with or read this kiosk.
public enum FirestorePaths {
    public static let households = "households"
    public static let members = "members"
    public static let captions = "captions"
    public static let pairingCodes = "pairingCodes"
    public static let notices = "notices"
    public static let photos = "photos"
    public static let letters = "letters"

    public static let kioskUid = "kioskUid"
    public static let createdAt = "createdAt"
    public static let role = "role"
    public static let joinedAt = "joinedAt"
    public static let householdId = "householdId"
    public static let createdBy = "createdBy"
    public static let expiresAt = "expiresAt"

    public static let roleKiosk = "kiosk"
    public static let roleFamily = "family"
}

/// Field names of `households/{id}/captions/{captionId}`; the rules require exactly these.
public enum CaptionFields {
    public static let text = "text"
    public static let source = "source"
    public static let capturedAt = "capturedAt"
    public static let createdAt = "createdAt"
}
