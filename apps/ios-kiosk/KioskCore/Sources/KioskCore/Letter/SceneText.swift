/*
 * Checks the scene the model wrote for Ano's illustration (docs/experience.md, "Ano's
 * illustration"; port of Android's `letter/SceneText.kt`). The answer must be exactly one
 * JSON object with the four fields; then, in pure code: lower-case short phrases, nothing
 * off-limits for a picture, no name, and an activity the letter mentions. Anything else is
 * no scene, and the family sees no picture.
 */

/// The place of a scene whose place the letter does not mention: it adds nothing the letter does not imply.
public let sceneGenericPlace = "home"

/// The scene's fields as the model wrote them, before any check.
struct SceneAnswer: Equatable {
    let place: String
    let activity: String
    let objects: [String]
    let timeOfDay: String
}

private let sceneKeys: Set<String> = ["place", "activity", "objects", "timeOfDay"]
private let fenced = LetterRegex("^`{3,}[A-Za-z]*\\s*(.*?)\\s*`{3,}$", dotMatchesAll: true)
private let whitespace = LetterRegex("\\s+")

/// Lower-case English words, single-spaced; an apostrophe or hyphen only inside a word.
private let field = LetterRegex("^[a-z]+([ '-][a-z]+)*$")
private let word = LetterRegex("[A-Za-z]+('[A-Za-z]+)?")
private let sentenceBreak = LetterRegex("(?<=[.!?\u{2026}][\"\u{201D}\u{2019}')]?)\\s+")

/// Words a picture never shows, beyond the letter's own (`isOffLimits`): the bed and sleep,
/// clothes and dressing, health aids, crying, being alone.
private let pictureOffLimits = LetterRegex(
    "\\b("
        + "bed|beds|bedtime|bedding|bedside|futon|sleep|sleeps|sleeping|slept|asleep|nap|naps|napping|napped|"
        + "doze|dozes|dozing|dozed|lying|lie|lies|"
        + "dress|dresses|dressing|dressed|clothes|clothing|nightwear|nightgown|nightdress|nightclothes|pajamas|pyjamas|"
        + "robe|bathrobe|bathtub|bare|"
        + "medical|nurse|wheelchair|crutch|crutches|cane|walker|bandage|bandages|"
        + "weep|weeping|wept|sob|sobbing|tearful|alone"
        + ")\\b"
)

/// Small words that say nothing the letter could leave out ("with", "the", "back").
private let smallWords: Set<String> = [
    "a", "an", "the", "some", "with", "without", "on", "in", "at", "by", "from", "to", "of", "for", "and", "or",
    "into", "onto", "off", "up", "out", "back", "down", "around", "over", "near", "under", "while", "after",
    "before", "again", "just", "still", "also", "together", "there", "here", "this", "that", "these", "those",
    "her", "his", "their", "its", "my", "our", "your", "she", "he", "they", "it", "one", "bit", "little", "few"
]

/// The scene in `raw` (the model's answer) for `letterText`, or nil when there is none:
/// not exactly one JSON object with `place`, `activity`, `objects` (0 to 3) and `timeOfDay`
/// (morning, afternoon, evening, night); a field empty, over `sceneMaxFieldChars` or not
/// plain lower-case words (fields are lower-cased and single-spaced first); an off-limits word
/// anywhere; one of `names` (registered people) or a word the letter only writes as a name;
/// or an activity the letter does not mention. A place the letter does not mention becomes
/// `sceneGenericPlace`; objects it does not mention are dropped.
public func sceneFrom(_ raw: String?, letterText: String, names: [String] = []) -> LetterScene? {
    guard let answer = parseSceneAnswer(raw), answer.objects.count <= sceneMaxObjects,
          let place = sceneField(answer.place),
          let activity = sceneField(answer.activity),
          let timeOfDay = TimeOfDay.of(sceneField(answer.timeOfDay))
    else { return nil }
    let objects = answer.objects.compactMap(sceneField)
    guard objects.count == answer.objects.count else { return nil }
    let fields = [place, activity] + objects
    if fields.contains(where: { isOffLimits($0) || pictureOffLimits.contains(in: $0) }) { return nil }
    let letter = LetterWords(letterText, names: names)
    if fields.contains(where: letter.hasName) || !letter.mentionsActivity(activity) { return nil }
    let shownPlace = letter.mentionsAll(place) ? place : sceneGenericPlace
    return LetterScene(place: shownPlace, activity: activity, objects: distinct(objects.filter(letter.mentionsAll)), timeOfDay: timeOfDay)
}

/// Exactly one JSON object with the four fields of their types (a code fence around it is allowed).
func parseSceneAnswer(_ raw: String?) -> SceneAnswer? {
    guard let trimmed = raw?.trimmed else { return nil }
    let text = fenced.wholeMatchGroup(trimmed, 1) ?? trimmed
    guard case .fields(let fields)? = parseSceneJson(text), Set(fields.keys) == sceneKeys,
          case .items(let items)? = fields["objects"],
          let place = fields["place"]?.textOrNil,
          let activity = fields["activity"]?.textOrNil,
          let timeOfDay = fields["timeOfDay"]?.textOrNil
    else { return nil }
    let objects = items.compactMap(\.textOrNil)
    guard objects.count == items.count else { return nil }
    return SceneAnswer(place: place, activity: activity, objects: objects, timeOfDay: timeOfDay)
}

private extension SceneJson {
    var textOrNil: String? {
        if case .text(let value) = self { value } else { nil }
    }
}

/// `text` lower-cased and single-spaced, without a closing full stop; nil unless plain words of at most 40 characters.
private func sceneField(_ text: String) -> String? {
    let lowered = whitespace.replacingAll(in: text.trimmed.lowercased(), with: " ")
    let value = lowered.removingSuffix(".").trimmed
    return value.kotlinLength <= sceneMaxFieldChars && field.matchesWhole(value) ? value : nil
}

/// The words of a phrase that carry its meaning (not `smallWords`).
private func contentWords(_ phrase: String) -> [String] {
    phrase.split(whereSeparator: { $0 == " " || $0 == "-" }).map(String.init).filter { !smallWords.contains($0) }
}

/// A word's rough stem, so "resting", "rested" and "rest", or "cups" and "cup", compare equal.
/// Deliberately simple: a word the letter writes differently only costs the picture.
func stem(_ word: String) -> String {
    let base = word.lowercased().removingSuffix("'s").removingSuffix("\u{2019}s")
    let count = base.count
    let cut: String
    if base.hasSuffix("ies") && count > 4 {
        cut = String(base.dropLast(3)) + "y"
    } else if base.hasSuffix("ing") && count > 5 {
        cut = undoubled(String(base.dropLast(3)))
    } else if base.hasSuffix("ed") && count > 4 {
        cut = undoubled(String(base.dropLast(2)))
    } else if base.hasSuffix("es") && count > 4 && "sxzh".contains(Array(base)[count - 3]) {
        cut = String(base.dropLast(2))
    } else if base.hasSuffix("s") && !base.hasSuffix("ss") && count > 3 {
        cut = String(base.dropLast(1))
    } else {
        cut = base
    }
    return cut.hasSuffix("e") && cut.count > 3 ? String(cut.dropLast(1)) : cut
}

/// "sitt" (from "sitting") is "sit"; "fall" stays.
private func undoubled(_ word: String) -> String {
    let letters = Array(word)
    guard letters.count >= 3, let last = letters.last, last == letters[letters.count - 2], !"lsz".contains(last) else { return word }
    return String(letters.dropLast())
}

/// What the letter says, word by word, and the names in it.
private struct LetterWords {
    private let stems: Set<String>
    private let nameWords: Set<String>
    private let namePatterns: [LetterRegex]

    init(_ letterText: String, names: [String]) {
        stems = Set(word.allMatches(in: letterText).map(stem))
        nameWords = writtenAsNames(letterText)
        namePatterns = names.map { $0.trimmed.lowercased() }.filter { !$0.isEmpty }
            .map { LetterRegex("(?<![a-z])\(LetterRegex.escape($0))(?![a-z])") }
    }

    func hasName(_ field: String) -> Bool {
        namePatterns.contains { $0.contains(in: field) }
            || field.split(whereSeparator: { $0 == " " || $0 == "-" }).contains { nameWords.contains(stem(String($0))) }
    }

    /// Every content word of `phrase` is in the letter (and there is one).
    func mentionsAll(_ phrase: String) -> Bool {
        let words = contentWords(phrase)
        return !words.isEmpty && words.allSatisfy(mentions)
    }

    /// The activity's things (every content word that is not an "-ing" verb, which the letter
    /// may word differently: "resting with tea" for "rest ... with tea") are in the letter,
    /// and so is at least one of its words.
    func mentionsActivity(_ activity: String) -> Bool {
        let words = contentWords(activity)
        return words.contains(where: mentions) && words.filter { !$0.hasSuffix("ing") }.allSatisfy(mentions)
    }

    private func mentions(_ word: String) -> Bool {
        stems.contains(stem(word))
    }
}

/// Stems of the words the letter writes only capitalised and not at a sentence start
/// ("Haruto"): names, even ones that are not registered. All-capital words ("TV") are not.
private func writtenAsNames(_ letterText: String) -> Set<String> {
    let inside = sentenceBreak.split(letterText).flatMap { word.allMatches(in: $0).dropFirst() }
    let lowerCase = Set(word.allMatches(in: letterText).filter { $0.first?.isLowercase == true }.map(stem))
    let capitalised = inside.filter { name in
        let letters = Array(name)
        return letters.count > 1 && letters[0].isUppercase && letters[1].isLowercase
    }
    return Set(capitalised.map(stem).filter { !lowerCase.contains($0) })
}

/// The first of each repeated item, in order (Kotlin's `distinct`).
private func distinct(_ items: [String]) -> [String] {
    items.reduce(into: [String]()) { kept, item in
        if !kept.contains(item) { kept.append(item) }
    }
}
