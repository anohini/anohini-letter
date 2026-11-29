/// Same limit as the `letters` security rule (counted in UTF-16 units, like Android).
public let maxLetterTextChars = 1_000

/// Field names of `households/{id}/letters/{day}` (Android's `LetterFields`); the rules
/// require exactly these, and the family apps read them.
public enum LetterFields {
    public static let text = "text"
    /// The letter's day, yyyy-MM-dd, the same as the document id.
    public static let day = "day"
    public static let writtenAt = "writtenAt"
    /// Server time of the send (the rules check it).
    public static let sentAt = "sentAt"
    /// The morning time (the room turned light); null when the letter went out without a morning.
    public static let upAt = "upAt"
    public static let source = "source"
    /// The moment Ano's illustration draws (`SceneFields`); null: no picture.
    public static let scene = "scene"

    /// Every field, as the rules require them.
    public static let all: Set<String> = [text, day, writtenAt, sentAt, upAt, source, scene]
}

/// Field names of the letter's `scene` map; the rules require exactly these.
public enum SceneFields {
    public static let place = "place"
    public static let activity = "activity"
    /// A list of 0 to 3 strings.
    public static let objects = "objects"
    /// "morning", "afternoon", "evening" or "night".
    public static let timeOfDay = "timeOfDay"
}

/// The letter's document as the rules expect it (Android's `LetterDocument.kt`), before the
/// Firestore types: the app turns `writtenAt` and `upAt` into timestamps and adds the server
/// time as `sentAt`. Text only: no note, no image, ever; the scene is words too.
public struct LetterDocument: Equatable, Sendable {
    /// One letter per day: the day (yyyy-MM-dd) is the document id.
    public let documentId: String
    public let text: String
    public let day: String
    public let writtenAt: TimestampParts
    /// Nil: written as null (no morning seen), still present.
    public let upAt: TimestampParts?
    public let source: String
    /// Nil: written as null (no picture), still present. One over the rules' limits is none.
    public let scene: LetterScene?

    public init(_ letter: DailyLetter) {
        documentId = letter.day.description
        text = letterTextForUpload(letter.text)
        day = letter.day.description
        writtenAt = timestampParts(millis: letter.writtenAtMillis)
        upAt = letter.upAtMillis.map { timestampParts(millis: $0) }
        source = letter.source.rawValue
        scene = letter.scene.flatMap { $0.isWellFormed ? $0 : nil }
    }

    /// The `scene` map: exactly its four fields, or nil.
    public var sceneMap: [String: Any]? {
        scene.map { scene in
            [
                SceneFields.place: scene.place,
                SceneFields.activity: scene.activity,
                SceneFields.objects: scene.objects,
                SceneFields.timeOfDay: scene.timeOfDay.wire
            ]
        }
    }
}

/// Cuts text to the rule limit without splitting a surrogate pair.
public func letterTextForUpload(_ text: String) -> String {
    guard text.utf16.count > maxLetterTextChars else { return text }
    var kept = String.UnicodeScalarView()
    var units = 0
    for scalar in text.unicodeScalars {
        let width = scalar.utf16.count
        if units + width > maxLetterTextChars { break }
        units += width
        kept.append(scalar)
    }
    return String(kept)
}
