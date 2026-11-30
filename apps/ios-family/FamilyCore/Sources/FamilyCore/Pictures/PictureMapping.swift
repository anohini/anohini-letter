import Foundation

/*
 * `households/{id}/illustrations/{day}` (see `firebase/firestore.rules`): reading it
 * strictly, and the exact keys each write carries. The people and their portraits are in
 * `People/PeopleMapping.swift`. Android: `pictures/PictureMapping.kt` and
 * `FirestorePictureRepository.kt`.
 */

/// Field names of `illustrations/{yyyy-MM-dd}`, written by family members (first writer wins).
public enum IllustrationFields {
    /// Base64 JPEG, at most 900,000 characters.
    public static let image = "image"
    /// yyyy-MM-dd, equal to the document ID.
    public static let day = "day"
    public static let createdAt = "createdAt"
    public static let createdBy = "createdBy"
    public static let source = "source"
    /// The image model that drew it.
    public static let model = "model"

    /// The only value the rules accept: the picture is always drawn in the cloud.
    public static let sourceInCloud = "IN_CLOUD"
}

/// `illustrations/{id}` as an ``Illustration``, or nil when it cannot be shown: the day must
/// be the document ID, the source the cloud, and the image a readable JPEG.
public func illustrationOrNil(id: String, data: [String: Any]) -> Illustration? {
    guard let day = LocalDay(id), day.description == id,
          (data[IllustrationFields.day] as? String) == id,
          (data[IllustrationFields.source] as? String) == IllustrationFields.sourceInCloud,
          let jpeg = decodePictureBase64(data[IllustrationFields.image])
    else { return nil }
    let model = data[IllustrationFields.model] as? String ?? ""
    return Illustration(day: day, jpeg: jpeg, model: model)
}

/// The `illustrations/{day}` write: exactly the keys the rules allow, `serverTime` as
/// `createdAt` (the app passes `FieldValue.serverTimestamp()`).
public func illustrationDocument(_ illustration: Illustration, uid: String, serverTime: Any) -> [String: Any] {
    [
        IllustrationFields.image: encodePictureBase64(illustration.jpeg),
        IllustrationFields.day: illustration.day.description,
        IllustrationFields.createdAt: serverTime,
        IllustrationFields.createdBy: uid,
        IllustrationFields.source: IllustrationFields.sourceInCloud,
        IllustrationFields.model: illustration.model
    ]
}
