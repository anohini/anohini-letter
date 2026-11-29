import Foundation

/*
 * The prompt for Ano's daily letter (docs/experience.md, "Ano's voice"; port of Android's
 * `letter/LetterPrompt.kt`, word for word): text only, the day's notes in, one short
 * paragraph out. The rules mirror the caption prompt (soft wording, no medical or safety
 * judgments, people named only as the notes name them) and add the letter's own: 3 to 5
 * sentences, specific moments, private moments left out, and one small thing to talk about
 * at the end, never a task. The app signs the letter as Ano, so the model is told not to.
 * `cleanLetter` enforces what a small model may still miss. Times come only from the notes:
 * each note line carries its part of the day (`partOfDay`), and the prompt holds no example
 * time of its own, since a small model copies examples.
 */

/// At most this many notes go into the prompt (a small on-device model's input is small).
public let letterMaxPromptNotes = 40

/// The notes in the prompt stay under this many characters (about a thousand tokens).
public let letterMaxPromptChars = 4_000

/// The letter of a day without a single note: one line, written on the kiosk without a model.
public let quietDayLetter = "It seems to have been a quiet day at home."

/// How the letter may refer to people: as the notes do (on the device), or never by name (the cloud).
public enum LetterPeople: Sendable {
    case asInNotes
    case anonymous
}

private let letterTask =
    "Write a short letter to a family about one day at home, using only the notes below. "
    + "The notes were written during the day by a small terminal in the home; each starts with its local time "
    + "and the part of the day it falls in."

private let peopleAsInNotes =
    "Refer to people the way the notes do: use a name only where the notes use it, and otherwise "
    + "\"someone\" or \"a person\". Never use any other name."

private let peopleAnonymous =
    "Refer to people only as \"someone\" or \"a person\", and never use a name."

private func letterRules(_ people: LetterPeople) -> [String] {
    [
        "3 to 5 short sentences in plain English, as one paragraph. No greeting, no title, no list, no signature.",
        "Warm and specific: choose a few real moments from the notes. Never add anything the notes do not say.",
        "Take when a moment happened only from its own note, and say it in plain words for the part of the day "
            + "given with that note: \"in the morning\", \"around noon\", \"in the afternoon\", \"in the evening\", "
            + "or \"at night\". Never write a clock time, never give a time the notes do not show, and if unsure, "
            + "leave the time out.",
        "Write in the third person. " + (people == .asInNotes ? peopleAsInNotes : peopleAnonymous),
        "Use soft wording such as \"seemed to\"; never state anything as certain.",
        "Never make medical, health, safety, mood, or facial-expression judgments, and never guess anyone's age.",
        "Leave out bathing, dressing, the toilet, the bedroom, and anything that could embarrass the person.",
        "If the same thing happened many times, mention it once. Do not count people, and do not mention "
            + "the notes, the terminal, or a camera.",
        "If the notes only say the room was empty or quiet, say it seemed to be a quiet day.",
        "End with one small thing from the day that would be nice to talk about, written as a plain statement. "
            + "Never ask the family to do anything: no requests, no advice, no questions."
    ]
}

/// The whole prompt: the task, the rules, the `noteLines` and the cue for the letter.
public func letterPrompt(_ noteLines: [String], people: LetterPeople) -> String {
    letterTask + "\n\nHow to write it:\n"
        + letterRules(people).map { "- \($0)\n" }.joined()
        + "\nNotes:\n" + noteLines.map { "\($0)\n" }.joined()
        + "\nLetter:"
}

private let whitespace = LetterRegex("\\s+")

/// The day's notes as prompt lines ("07:40 (morning) Someone seems to be making tea."), in time
/// order, each with its local time and its `partOfDay`.
/// A note that repeats the one before it (same words) is given once, blank notes not at all,
/// and a long day is thinned evenly to `maxNotes` lines and `maxChars` characters, always
/// keeping the first and the last note.
public func noteLines(
    _ notes: [DayNote],
    timeZone: TimeZone,
    maxNotes: Int = letterMaxPromptNotes,
    maxChars: Int = letterMaxPromptChars
) -> [String] {
    let texts = stablySorted(notes, by: \.capturedAtMillis)
        .map { (at: $0.capturedAtMillis, text: whitespace.replacingAll(in: $0.text.trimmed, with: " ")) }
        .filter { $0.text.hasLetterOrDigit }
    let kept = texts.reduce(into: [(at: Int64, text: String)]()) { kept, note in
        let repeats = kept.last.map { normalizeForComparison($0.text) == normalizeForComparison(note.text) } ?? false
        if !repeats { kept.append(note) }
    }
    let lines = kept.map { noteLine(LocalDate.of(millis: $0.at, in: timeZone).time, $0.text) }
    var count = min(lines.count, maxNotes)
    while count > 1 && joinedLength(evenly(lines, count)) > maxChars { count -= 1 }
    return evenly(lines, count)
}

/// `text` with each registered name (whole words, any case) replaced by "someone", for the
/// cloud tier: family names never go to the cloud model, as with captions.
public func withoutNames(_ text: String, _ names: [String]) -> String {
    let longestFirst = stablySorted(names.map(\.trimmed).filter { !$0.isEmpty }) { -$0.kotlinLength }
    let replaced = longestFirst.reduce(text) { current, name in wholeWord(name).replacingAll(in: current, with: "someone") }
    return replaced.hasPrefix("someone") ? "S" + replaced.dropFirst() : replaced
}

private func wholeWord(_ name: String) -> LetterRegex {
    LetterRegex("(?<![\\p{L}\\p{N}])\(LetterRegex.escape(name))(?![\\p{L}\\p{N}])", ignoreCase: true)
}

/// One prompt line: "HH:mm (part of the day) text".
private func noteLine(_ time: LocalTime, _ text: String) -> String {
    let pad: (Int) -> String = { $0 < 10 ? "0\($0)" : "\($0)" }
    return "\(pad(time.hour)):\(pad(time.minute)) (\(partOfDay(time).label)) \(text)"
}

/// `count` items spread evenly over `items`, the first and the last always among them.
private func evenly<T>(_ items: [T], _ count: Int) -> [T] {
    if count >= items.count { return items }
    if count <= 0 { return [] }
    if count == 1 { return [items[items.count - 1]] }
    return (0..<count).map { items[$0 * (items.count - 1) / (count - 1)] }
}

private func joinedLength(_ lines: [String]) -> Int {
    lines.reduce(0) { $0 + $1.kotlinLength } + max(lines.count - 1, 0)
}
