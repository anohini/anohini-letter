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
    public static let people = "people"
    public static let portraits = "portraits"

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

/// Field names of `households/{id}/people/{personId}`; the rules require exactly these.
public enum PersonFields {
    public static let name = "name"
    /// The face photo as base64 JPEG text (`maxFaceBase64Chars`).
    public static let face = "face"
    public static let addedAt = "addedAt"
    public static let addedBy = "addedBy"
    /// Always true: the photo was taken with the person's OK.
    public static let consent = "consent"
}

/// Field names of `households/{id}/portraits/{personId}`; the rules require exactly these.
public enum PortraitFields {
    /// The drawing as base64 JPEG text (`maxPortraitBase64Chars`).
    public static let image = "image"
    public static let createdAt = "createdAt"
    public static let createdBy = "createdBy"
    /// The image model's name.
    public static let model = "model"
}
