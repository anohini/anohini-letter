import Foundation

/*
 * `households/{id}/people/{personId}` and `households/{id}/portraits/{personId}` (see
 * `firebase/firestore.rules`): reading them strictly, and the exact keys each write carries.
 * Written by the kiosk and by family phones.
 */

/// Field names of `people/{personId}`.
public enum PersonFields {
    /// 1 to 20 characters, the name as typed (kiosk `FaceName` rules); never changed by an update.
    public static let name = "name"
    /// Base64 JPEG, at most 300,000 characters: the photo the person agreed to.
    public static let face = "face"
    public static let addedAt = "addedAt"
    public static let addedBy = "addedBy"
    /// Always true: the photo was taken or chosen with the person's OK.
    public static let consent = "consent"
}

/// Field names of `portraits/{personId}`.
public enum PortraitFields {
    /// Base64 JPEG, at most 900,000 characters (the drawing, 1:1).
    public static let image = "image"
    public static let createdAt = "createdAt"
    public static let createdBy = "createdBy"
    /// The image model that drew it, 1 to 100 characters.
    public static let model = "model"
}

/// `people/{id}` as a ``Person``, or nil when it cannot be used: no consent, no name, or no
/// readable face JPEG. The server time may still be pending on this phone, so it is not required.
public func personOrNil(id: String, data: [String: Any]) -> Person? {
    guard !id.isEmpty,
          isExactlyTrue(data[PersonFields.consent]),
          let name = storedName(data[PersonFields.name]),
          let face = decodePictureBase64(data[PersonFields.face], maxChars: maxFaceBase64Chars)
    else { return nil }
    return Person(
        id: id,
        name: name,
        face: face,
        addedBy: data[PersonFields.addedBy] as? String ?? "",
        addedAtMillis: millisOrNil(data[PersonFields.addedAt])
    )
}

/// `portraits/{id}` as a ``Portrait``, or nil when its image is not a readable JPEG.
public func portraitOrNil(id: String, data: [String: Any]) -> Portrait? {
    guard !id.isEmpty, let jpeg = decodePictureBase64(data[PortraitFields.image]) else { return nil }
    return Portrait(personId: id, jpeg: jpeg, model: data[PortraitFields.model] as? String ?? "")
}

/// The `people/{id}` write: exactly the keys the rules allow, with consent; `serverTime` as
/// `addedAt` (the app passes `FieldValue.serverTimestamp()`).
public func personDocument(name: String, face: Data, uid: String, serverTime: Any) -> [String: Any] {
    [
        PersonFields.name: name,
        PersonFields.face: encodePictureBase64(face),
        PersonFields.addedAt: serverTime,
        PersonFields.addedBy: uid,
        PersonFields.consent: true
    ]
}

/// The `portraits/{id}` write: exactly the keys the rules allow.
public func portraitDocument(_ portrait: Portrait, uid: String, serverTime: Any) -> [String: Any] {
    [
        PortraitFields.image: encodePictureBase64(portrait.jpeg),
        PortraitFields.createdAt: serverTime,
        PortraitFields.createdBy: uid,
        PortraitFields.model: portrait.model
    ]
}

/// The stored name, trimmed: 1 to ``maxPersonNameLength`` characters on one line. Read as the
/// kiosk wrote it (the rules check its length); only a blank or broken one is dropped.
private func storedName(_ raw: Any?) -> String? {
    guard let text = trimmedOrNil(raw as? String),
          text.unicodeScalars.count <= maxPersonNameLength,
          !text.unicodeScalars.contains(where: { CharacterSet.controlCharacters.contains($0) || CharacterSet.newlines.contains($0) })
    else { return nil }
    return text
}

/// A stored boolean that is exactly `true`: not the number 1, not the text "true".
func isExactlyTrue(_ raw: Any?) -> Bool {
    guard let number = raw as? NSNumber, CFGetTypeID(number) == CFBooleanGetTypeID() else { return false }
    return number.boolValue
}
