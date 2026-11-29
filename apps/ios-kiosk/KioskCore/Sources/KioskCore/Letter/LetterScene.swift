/// Each scene field (the place, the activity, one object) is at most this many characters, as in the rules.
public let sceneMaxFieldChars = 40

/// A scene names at most this many objects, as in the rules.
public let sceneMaxObjects = 3

/// When the scene happens, as Ano's illustration draws the light. The raw value is the
/// lower-case name the model answers with and Firestore keeps ("afternoon").
public enum TimeOfDay: String, CaseIterable, Sendable {
    case morning
    case afternoon
    case evening
    case night

    /// The wire name ("afternoon").
    public var wire: String { rawValue }

    public static func of(_ wire: String?) -> TimeOfDay? {
        wire.flatMap(TimeOfDay.init(rawValue:))
    }
}

/// The one calm, everyday moment of a letter that Ano's illustration draws
/// (docs/experience.md, "Ano's illustration"; port of Android's `LetterScene`): written on
/// the kiosk from the finished letter (`sceneFrom`), never from the camera, and sent with the
/// letter. Short lower-case English phrases without names; the family app builds the
/// picture's prompt from them.
public struct LetterScene: Equatable, Sendable {
    /// Where, e.g. "sofa", "kitchen table", "veranda".
    public let place: String
    /// What the person is doing, without a subject, e.g. "resting with tea".
    public let activity: String
    /// Up to `sceneMaxObjects` things in the moment, e.g. "cup", "cushion".
    public let objects: [String]
    public let timeOfDay: TimeOfDay

    public init(place: String, activity: String, objects: [String], timeOfDay: TimeOfDay) {
        self.place = place
        self.activity = activity
        self.objects = objects
        self.timeOfDay = timeOfDay
    }

    /// True when the scene fits the rules' limits: non-empty fields of at most 40 characters, at most 3 objects.
    public var isWellFormed: Bool {
        objects.count <= sceneMaxObjects && ([place, activity] + objects).allSatisfy { field in
            !field.allSatisfy(\.isWhitespace) && field.utf16.count <= sceneMaxFieldChars
        }
    }
}
