import Foundation

/*
 * The scene of a letter (`letters/{day}.scene`, docs/experience.md section 7, "Ano's
 * illustration"), ported from Android's `LetterScene.kt`: the kiosk's on-device model reads
 * the finished letter and writes where she was, what she was doing, up to three objects,
 * the time of day and, optionally, the registered people the moment names (0 to 3). The
 * family app reads it strictly and checks it again before anything is drawn: no private
 * scene (bath, toilet, bedroom, dressing), no health and no mood. When in doubt there is no
 * picture. The checked fields are the only words of a letter that ever reach the image
 * model; the people's names never do (only their portraits, as images).
 */

/// Same limit as the kiosk and the rules: at most this many objects in a scene.
public let maxSceneObjects = 3

/// Place, activity and each object are a few words; longer text is not a scene (the rules' `sceneText`).
public let maxSceneTextLength = 40

/// The time of day the scene happened, as stored.
public enum TimeOfDay: String, Equatable, Hashable, Sendable, CaseIterable {
    case morning
    case afternoon
    case evening
    case night

    /// Trimmed and in any case; nil for anything else.
    public init?(wire: Any?) {
        guard let value = (wire as? String)?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() else { return nil }
        self.init(rawValue: value)
    }
}

/// A checked scene: plain words only, at most `maxSceneObjects` objects, and the names of
/// the people in it (at most `maxScenePeople`, in the order the kiosk gave them).
public struct LetterScene: Equatable, Hashable, Sendable {
    public let place: String
    public let activity: String
    public let objects: [String]
    public let timeOfDay: TimeOfDay
    /// The registered names the moment names; empty: nobody (or an older kiosk, or the iOS kiosk).
    public let people: [String]

    public init(place: String, activity: String, objects: [String], timeOfDay: TimeOfDay, people: [String] = []) {
        self.place = place
        self.activity = activity
        self.objects = objects
        self.timeOfDay = timeOfDay
        self.people = people
    }
}

private enum SceneKeys {
    static let place = "place"
    static let activity = "activity"
    static let objects = "objects"
    static let timeOfDay = "timeOfDay"
    static let people = "people"
}

private let privateWords =
    "baths?|bathe[ds]?|bathing|bathtubs?|bathrooms?|showers?|showered|showering|towels?|toilets?|" +
    "restrooms?|lavatory|lavatories|washrooms?|beds?|bedside|bedrooms?|undress(?:es|ed|ing)?|" +
    "dressing|dressed|naked|nude|underwear|lingerie|robes?|bathrobes?|pajamas?|pyjamas?|" +
    "nightgowns?|nightwear|nightclothes|cameras?|selfies?"

private let healthWords =
    "hospitals?|clinics?|doctors?|nurses?|medical|medicines?|medications?|pills?|injections?|" +
    "wheelchairs?|crutch(?:es)?|bandages?|injury|injuries|injured|ambulances?|sick|ill|illness|" +
    "unwell|pain|hurt|fell|fallen"

private let moodWords =
    "sad|sadly|crying|cried|cries|tears|tired|exhausted|lonely|upset|angry|worried|anxious|" +
    "depressed|confused|bored"

/// Compiled once; `NSRegularExpression` is immutable and safe to share.
private struct ScenePatterns: @unchecked Sendable {
    let offLimits: NSRegularExpression
    /// Letters, digits, spaces and a little punctuation; no colons, quotes, or line breaks.
    let plainWords: NSRegularExpression
    /// Several sentences are an instruction, not a scene.
    let secondSentence: NSRegularExpression
    let whitespace: NSRegularExpression

    static let shared = ScenePatterns()

    private init() {
        // The patterns are constants; a failure here is a programming error caught by the tests.
        // swiftlint:disable force_try
        offLimits = try! NSRegularExpression(pattern: "\\b(?:\(privateWords)|\(healthWords)|\(moodWords))\\b", options: .caseInsensitive)
        plainWords = try! NSRegularExpression(pattern: "^[\\p{L}\\p{N} ,.'\u{2019}&-]+$")
        secondSentence = try! NSRegularExpression(pattern: "[.]\\s*\\S")
        whitespace = try! NSRegularExpression(pattern: "\\s+")
        // swiftlint:enable force_try
    }
}

private extension NSRegularExpression {
    func matchesWhole(_ text: String) -> Bool {
        let range = NSRange(text.startIndex..., in: text)
        return firstMatch(in: text, range: range).map { $0.range == range } ?? false
    }

    func containsMatch(_ text: String) -> Bool {
        firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) != nil
    }
}

/// The stored scene, read and checked; nil when there is none or it must not be drawn.
public func sceneOrNil(_ raw: Any?) -> LetterScene? {
    guard let scene = parseScene(raw), isDrawableScene(scene) else { return nil }
    return scene
}

/// The stored scene read strictly: nil when it is missing or malformed. Not yet checked.
public func parseScene(_ raw: Any?) -> LetterScene? {
    guard let fields = raw as? [String: Any],
          let place = sceneWords(fields[SceneKeys.place]),
          let activity = sceneWords(fields[SceneKeys.activity]),
          let timeOfDay = TimeOfDay(wire: fields[SceneKeys.timeOfDay]),
          let objects = sceneObjects(fields[SceneKeys.objects]),
          let people = scenePeople(fields[SceneKeys.people])
    else { return nil }
    return LetterScene(place: place, activity: activity, objects: objects, timeOfDay: timeOfDay, people: people)
}

/// False when any word of the scene is a private scene, health, or a mood (whole words, any
/// case). The people's names are not words of the picture: they never reach the model.
public func isDrawableScene(_ scene: LetterScene) -> Bool {
    ([scene.place, scene.activity] + scene.objects).allSatisfy { !ScenePatterns.shared.offLimits.containsMatch($0) }
}

/// Missing objects are none; blank or odd ones are dropped; at most `maxSceneObjects`. Not a list: nil.
private func sceneObjects(_ raw: Any?) -> [String]? {
    guard let raw, !(raw is NSNull) else { return [] }
    guard let list = raw as? [Any] else { return nil }
    return Array(list.compactMap(sceneWords).prefix(maxSceneObjects))
}

/// Missing people are nobody; names that are not a person's name are dropped, and each name
/// comes once (whatever its case); at most `maxScenePeople`. Not a list: nil.
private func scenePeople(_ raw: Any?) -> [String]? {
    guard let raw, !(raw is NSNull) else { return [] }
    guard let list = raw as? [Any] else { return nil }
    let names = list.compactMap { ($0 as? String).flatMap(personNameOrNil) }
    let unique = names.reduce(into: [String]()) { kept, name in
        if !kept.contains(where: { isSamePersonName($0, name) }) { kept.append(name) }
    }
    return Array(unique.prefix(maxScenePeople))
}

/// A few plain words on one line; line breaks and control characters are not a scene.
private func sceneWords(_ raw: Any?) -> String? {
    guard let text = raw as? String, !text.unicodeScalars.contains(where: isISOControl) else { return nil }
    let trimmed = text.trimmingCharacters(in: .whitespaces)
    let words = ScenePatterns.shared.whitespace.stringByReplacingMatches(
        in: trimmed, range: NSRange(trimmed.startIndex..., in: trimmed), withTemplate: " "
    )
    let plain = !words.isEmpty && words.utf16.count <= maxSceneTextLength
        && ScenePatterns.shared.plainWords.matchesWhole(words)
        && !ScenePatterns.shared.secondSentence.containsMatch(words)
    return plain ? words : nil
}

/// Kotlin's `Char.isISOControl`: U+0000-U+001F and U+007F-U+009F.
private func isISOControl(_ scalar: Unicode.Scalar) -> Bool {
    scalar.value <= 0x1F || (0x7F...0x9F).contains(scalar.value)
}
