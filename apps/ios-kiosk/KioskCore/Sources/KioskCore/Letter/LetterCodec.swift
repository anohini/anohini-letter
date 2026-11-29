/*
 * Plain-text formats of the letter files on the kiosk (`FileLetterStore`; port of Android's
 * `letter/LetterCodec.kt`, the same formats): one note per line (id, time, route, text,
 * tab-separated) and the letter state as key=value lines. Anything unreadable is skipped,
 * never fatal: a broken line is one note lost, a broken field one value.
 */

private let whitespace = LetterRegex("\\s+")

private let writtenDayKey = "writtenDay"
private let lastSentDayKey = "lastSentDay"
private let pendingDayKey = "pendingDay"
private let pendingTextKey = "pendingText"
private let pendingSourceKey = "pendingSource"
private let pendingWrittenAtKey = "pendingWrittenAt"
private let pendingUpAtKey = "pendingUpAt"
private let scenePlaceKey = "pendingScenePlace"
private let sceneActivityKey = "pendingSceneActivity"
private let sceneObjectsKey = "pendingSceneObjects"
private let sceneTimeOfDayKey = "pendingSceneTimeOfDay"
private let objectSeparator: Character = "|"

/// Tabs and line breaks would break the formats: all whitespace becomes single spaces.
func oneLine(_ text: String) -> String {
    whitespace.replacingAll(in: text.trimmed, with: " ")
}

func encodeNotes(_ notes: [DayNote]) -> String {
    notes.map { "\(oneLine($0.id))\t\($0.capturedAtMillis)\t\($0.source.rawValue)\t\(oneLine($0.text))\n" }.joined()
}

func decodeNotes(_ text: String) -> [DayNote] {
    text.kotlinLines.compactMap(decodeNote)
}

private func decodeNote(_ line: String) -> DayNote? {
    let parts = line.split(separator: "\t", maxSplits: 3, omittingEmptySubsequences: false).map(String.init)
    guard parts.count == 4, !parts[0].isEmpty,
          let capturedAt = Int64(parts[1]),
          let source = CaptionSource(rawValue: parts[2])
    else { return nil }
    return DayNote(id: parts[0], capturedAtMillis: capturedAt, text: parts[3], source: source)
}

func encodeState(_ state: LetterState) -> String {
    let pending = state.pending
    let fields: [(String, String)?] = [
        state.writtenDay.map { (writtenDayKey, $0.description) },
        state.lastSentDay.map { (lastSentDayKey, $0.description) },
        pending.map { (pendingDayKey, $0.day.description) },
        pending.map { (pendingWrittenAtKey, "\($0.writtenAtMillis)") },
        pending.map { (pendingSourceKey, $0.source.rawValue) },
        pending?.upAtMillis.map { (pendingUpAtKey, "\($0)") },
        pending.map { (pendingTextKey, oneLine($0.text)) }
    ]
    let all = fields.compactMap { $0 } + (pending?.scene.map(sceneFields) ?? [])
    return all.map { "\($0.0)=\($0.1)\n" }.joined()
}

/// The scene's lines; an object never holds the separator (a scene's words are letters only).
private func sceneFields(_ scene: LetterScene) -> [(String, String)] {
    let objects = scene.objects.map { oneLine($0).replacingOccurrences(of: String(objectSeparator), with: " ") }
    return [
        (scenePlaceKey, oneLine(scene.place)),
        (sceneActivityKey, oneLine(scene.activity)),
        (sceneObjectsKey, objects.joined(separator: String(objectSeparator))),
        (sceneTimeOfDayKey, scene.timeOfDay.wire)
    ]
}

func decodeState(_ text: String) -> LetterState {
    let pairs: [(String, String)] = text.kotlinLines.compactMap { line in
        guard let equals = line.firstIndex(of: "="), equals > line.startIndex else { return nil }
        return (String(line[..<equals]), String(line[line.index(after: equals)...]))
    }
    let fields = Dictionary(pairs, uniquingKeysWith: { _, last in last })
    return LetterState(
        writtenDay: fields[writtenDayKey].flatMap(LocalDate.parse),
        pending: decodePending(fields),
        lastSentDay: fields[lastSentDayKey].flatMap(LocalDate.parse)
    )
}

private func decodePending(_ fields: [String: String]) -> DailyLetter? {
    guard let day = fields[pendingDayKey].flatMap(LocalDate.parse),
          let text = fields[pendingTextKey], !text.allSatisfy(\.isWhitespace),
          let source = fields[pendingSourceKey].flatMap(CaptionSource.init(rawValue:)),
          let writtenAt = fields[pendingWrittenAtKey].flatMap({ Int64($0) })
    else { return nil }
    return DailyLetter(
        day: day,
        text: text,
        source: source,
        writtenAtMillis: writtenAt,
        upAtMillis: fields[pendingUpAtKey].flatMap { Int64($0) },
        scene: decodeScene(fields)
    )
}

/// The waiting letter's scene; a missing or broken one is none (the letter keeps its text).
private func decodeScene(_ fields: [String: String]) -> LetterScene? {
    guard let place = fields[scenePlaceKey], let activity = fields[sceneActivityKey],
          let timeOfDay = TimeOfDay.of(fields[sceneTimeOfDayKey])
    else { return nil }
    let objects = (fields[sceneObjectsKey] ?? "").split(separator: objectSeparator, omittingEmptySubsequences: false)
        .map { String($0).trimmed }.filter { !$0.isEmpty }
    let scene = LetterScene(place: place, activity: activity, objects: objects, timeOfDay: timeOfDay)
    return scene.isWellFormed ? scene : nil
}
