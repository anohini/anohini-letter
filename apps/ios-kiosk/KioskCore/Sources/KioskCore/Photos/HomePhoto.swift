import Foundation

/// Photos shown by the idle photo frame, newest first.
public let maxFramePhotos = 30

/// A family photo sent on purpose for the home photo frame (`households/{id}/photos`).
/// Not a camera frame: these never enter the captioning pipeline. `note` is the few words
/// the family wrote with it and `from` the name the sender typed (each nil when none).
///
/// Photos are never edited (the rules allow create and delete only), so two values with the
/// same id, time, words and size are the same photo; equality does not compare the bytes.
public struct HomePhoto: Identifiable, Equatable, Sendable {
    public let id: String
    public let jpeg: Data
    public let width: Int
    public let height: Int
    public let addedAtMillis: Int64
    public let note: String?
    public let from: String?

    public init(id: String, jpeg: Data, width: Int, height: Int, addedAtMillis: Int64, note: String? = nil, from: String? = nil) {
        self.id = id
        self.jpeg = jpeg
        self.width = width
        self.height = height
        self.addedAtMillis = addedAtMillis
        self.note = note
        self.from = from
    }

    public static func == (lhs: HomePhoto, rhs: HomePhoto) -> Bool {
        lhs.id == rhs.id && lhs.addedAtMillis == rhs.addedAtMillis && lhs.width == rhs.width
            && lhs.height == rhs.height && lhs.note == rhs.note && lhs.from == rhs.from
            && lhs.jpeg.count == rhs.jpeg.count
    }
}

/// Field names of `households/{id}/photos/{photoId}` (written by the family app).
public enum PhotoFields {
    public static let jpeg = "jpeg"
    public static let width = "width"
    public static let height = "height"
    public static let addedAt = "addedAt"
    /// Optional: a few words with the photo (1-80 characters).
    public static let note = "note"
    /// Optional, only with `note`: the name the sender typed (1-20 characters).
    public static let from = "from"
}

/// A text field of a photo document as shown: trimmed, or nil when missing, blank or not text.
public func photoText(_ raw: Any?) -> String? {
    guard let text = raw as? String else { return nil }
    let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
    return trimmed.isEmpty ? nil : trimmed
}
