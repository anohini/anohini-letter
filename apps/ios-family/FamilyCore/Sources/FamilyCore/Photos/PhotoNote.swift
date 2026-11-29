/// The words sent with a photo take at most this many characters (as the Firestore rules).
public let photoNoteMaxChars = 80

/// The sender's name takes at most this many characters (as the Firestore rules).
public let senderNameMaxChars = 20

/// A few words sent with a photo, shown on the home terminal while the photo hangs, and the
/// name the sender typed (`from`; nil: "From your family"). Both trimmed, never blank.
public struct PhotoNote: Equatable, Sendable {
    public let text: String
    public let from: String?

    public init(text: String, from: String?) {
        self.text = text
        self.from = from
    }
}

/// What the family typed on the sending screen, as shown in the fields (one line each,
/// within the limits). Immutable.
public struct PhotoNoteDraft: Equatable, Sendable {
    public let message: String
    public let name: String

    public init(message: String = "", name: String = "") {
        self.message = message
        self.name = name
    }

    public func withMessage(_ raw: String) -> PhotoNoteDraft {
        PhotoNoteDraft(message: limitOneLine(raw, max: photoNoteMaxChars), name: name)
    }

    public func withName(_ raw: String) -> PhotoNoteDraft {
        PhotoNoteDraft(message: message, name: limitOneLine(raw, max: senderNameMaxChars))
    }

    /// After a send: the words are cleared for the next photo; the name stays.
    public func clearingMessage() -> PhotoNoteDraft {
        PhotoNoteDraft(name: name)
    }

    /// The note to write with the photos: none for a blank message; `from` only with a name.
    public var photoNote: PhotoNote? {
        guard let text = trimmedOrNil(message) else { return nil }
        return PhotoNote(text: text, from: trimmedOrNil(name))
    }
}

/// The optional fields of a photo document: `note` with words, `from` too with a name.
public func photoNoteFields(_ note: PhotoNote?) -> [String: String] {
    guard let note else { return [:] }
    var fields = [PhotoFields.note: note.text]
    if let from = note.from { fields[PhotoFields.from] = from }
    return fields
}

/// "17 / 80" under the words field.
public func photoNoteCounter(_ message: String) -> String {
    "\(message.utf16.count) / \(photoNoteMaxChars)"
}
