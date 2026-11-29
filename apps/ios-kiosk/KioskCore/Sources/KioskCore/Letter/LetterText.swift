/*
 * The cleanup of a model's letter (port of Android's `letter/LetterText.kt`, pattern for
 * pattern, on ICU like Android).
 */

/// A letter keeps at most this many sentences (Ano's voice: 3 to 5 short ones).
public let letterMaxSentences = 5

/// A letter is cut to at most this many characters (sentence by sentence, keeping the last).
public let letterMaxChars = 600

private let whitespace = LetterRegex("\\s+")
private let fence = LetterRegex("^`{3,}.*$")
private let title = LetterRegex("^(#.*|(\\*\\*|__)[^*_]+(\\*\\*|__):?)$")
private let greeting = LetterRegex("^(dear|hello|hi|good (morning|evening))\\b[^.!?]*,$", ignoreCase: true)
private let headingMark = LetterRegex("^#+\\s*")
private let listMarker = LetterRegex("^([-*\u{2022}]|\\d+[.)])\\s+")
private let emphasis = LetterRegex("\\*+|_{2,}")
private let label = LetterRegex(
    "^(here('s| is) (the |a |your |today's |tonight's )?(short |little )?letter[^:]*|(today's |tonight's |the )?letter)\\s*:\\s*",
    ignoreCase: true
)
private let signOffWords = "warmly|love|with love|lots of love|best wishes|best|yours|yours truly|kind regards|"
    + "regards|sincerely|with warmth|from"
private let signOffLine = LetterRegex("^[-\u{2013}\u{2014}~\\s]*((\(signOffWords))\\s*,?\\s*)?(ano)?[.!]?$", ignoreCase: true)
private let inlineSignOff = LetterRegex("\\s*([-\u{2013}\u{2014}~]\\s*|\\b(\(signOffWords))\\s*,?\\s*)ano[.!]?$", ignoreCase: true)
private let sentenceBreak = LetterRegex("(?<=[.!?\u{2026}][\"\u{201D}\u{2019}')]?)\\s+")
private let finished = LetterRegex("[.!?\u{2026}][\"\u{201D}\u{2019}')]?$")
private let doubleQuotes: Set<Character> = ["\"", "\u{201C}", "\u{201D}"]
private let closingMarks: Set<Character> = ["\"", "\u{201D}", "\u{2019}", "'", ")"]
private let openingQuotes: Set<Character> = ["\"", "\u{201C}", "'", "\u{2018}"]
private let unfinishedEnd: Set<Character> = [",", ";", ":", "-", " "]

/// A sentence about the model itself or the answer, not the day ("Sure! Here is the letter.").
private let meta = LetterRegex(
    "^((sure|okay|ok|certainly|of course)\\b|here('s| is) (the |a |your |today's |tonight's )?(short |little )?letter\\b)",
    ignoreCase: true
)

/// Asks the family to do something: a request, advice, or a question to them.
private let taskPatterns = [
    "^(please|call|phone|ask|check|remember|try|consider|visit|send|tell|let (her|him|them)|give|reach out|"
        + "make sure|be sure|don't|do not|why not|why don't|how about|maybe you|perhaps you|you)\\b",
    "\\bplease\\b",
    "\\byou (should|could|might|may|can|will|would|need|must)\\b",
    "\\bit (might|would|could|may) be (nice|good|lovely|worth|a good idea)\\b",
    "\\b(it's|it is) (worth|a good idea)\\b",
    "\\bremember to\\b",
    "\\bgive (her|him|them) a (quick )?(call|ring)\\b",
    "\\bcheck (on|in on|in with) (her|him|them)\\b",
    "\\breach out\\b",
    "\\bworth (a call|calling|asking|a visit)\\b"
].map { LetterRegex($0, ignoreCase: true) }

/// Words a letter never uses (docs/experience.md, promises 3 and "What Ano never does"):
/// private moments (bath, dressing, toilet, bedroom), health and safety, mood and faces.
/// A sentence with one of them is dropped; falling asleep on the sofa is not a fall.
private let offLimits = LetterRegex(
    "\\b("
        + "bath|baths|bathe|bathed|bathing|bathroom|shower|showers|showered|showering|toilet|toilets|"
        + "undress|undressed|undressing|naked|nude|underwear|bedroom|getting dressed|got dressed|"
        + "changing clothes|changed clothes|"
        + "medicine|medicines|medication|medications|pill|pills|doctor|doctors|hospital|clinic|sick|illness|"
        + "unwell|ill|pain|painful|hurt|hurts|injured|injury|dizzy|emergency|health|healthy|"
        + "(fell|fall|falls|fallen|falling)(?!\\s+asleep)|"
        + "happy|happily|sad|sadly|lonely|upset|worried|worry|anxious|angry|depressed|tired|exhausted|bored|"
        + "mood|cheerful|smile|smiled|smiles|smiling|frown|frowned|frowning|cry|cried|crying|tears|expression"
        + ")\\b",
    ignoreCase: true
)

/// Normalizes raw model output into the letter's one paragraph, or nil when nothing usable
/// remains (the next tier is then tried):
/// - drops code fences, a title, a preamble ("Here is the letter:"), a greeting, a signature
///   (the app signs as Ano), markdown and list markers, and wrapping quotes;
/// - joins the lines into one paragraph of single-spaced sentences;
/// - drops an unfinished last sentence (cut off by the token limit), sentences that ask the
///   family to do something or ask them a question, and sentences with off-limits words;
/// - keeps at most `maxSentences` (the first ones and the last, which is the thing to talk
///   about) and at most `maxChars` characters (dropping sentences before the last; a single
///   sentence over the cap is cut at a word and ends with an ellipsis).
public func cleanLetter(_ raw: String?, maxSentences: Int = letterMaxSentences, maxChars: Int = letterMaxChars) -> String? {
    guard let raw, let sentences = finishedSentences(paragraph(raw)) else { return nil }
    let kept = sentences.filter { !(isMeta($0) || isTaskLike($0) || isOffLimits($0)) }
    if kept.isEmpty { return nil }
    let text = fitChars(capSentences(kept, maxSentences), maxChars)
    return text.hasLetterOrDigit ? text : nil
}

/// True for a sentence that asks the family to do something, or asks them a question.
public func isTaskLike(_ sentence: String) -> Bool {
    let text = sentence.trimmed.trimmingStart(openingQuotes)
    return text.trimmingEnd(closingMarks).hasSuffix("?") || taskPatterns.contains { $0.contains(in: text) }
}

/// True for a sentence about private moments, health or safety, mood or faces.
public func isOffLimits(_ sentence: String) -> Bool {
    offLimits.contains(in: sentence)
}

private func isMeta(_ sentence: String) -> Bool {
    meta.contains(in: sentence.trimmed)
}

/// The body lines joined into one single-spaced paragraph, without the wrapping around it.
private func paragraph(_ raw: String) -> String {
    let lines = raw.kotlinLines.map(\.trimmed).filter { !$0.isEmpty && !fence.matchesWhole($0) }
    let body = Array(lines.drop(while: isPreambleLine).reversed().drop(while: isSignOffLine).reversed())
        .map { listMarker.replacingAll(in: headingMark.replacingAll(in: $0, with: ""), with: "") }
    let joined = whitespace.replacingAll(in: emphasis.replacingAll(in: body.joined(separator: " "), with: ""), with: " ").trimmed
    return stripQuotes(inlineSignOff.replacingAll(in: label.replacingAll(in: joined, with: ""), with: "").trimmed)
}

private func isPreambleLine(_ line: String) -> Bool {
    line.hasSuffix(":") || title.matchesWhole(line) || greeting.matchesWhole(line)
}

private func isSignOffLine(_ line: String) -> Bool {
    signOffLine.matchesWhole(emphasis.replacingAll(in: line, with: "").trimmed)
}

/// Removes quotes around the whole text, and a lone double quote at either end.
private func stripQuotes(_ text: String) -> String {
    var current = text
    while current.count >= 2 && isWrapped(current) { current = String(current.dropFirst().dropLast()).trimmed }
    if current.filter({ doubleQuotes.contains($0) }).count == 1 {
        current = current.trimmingStart(doubleQuotes).trimmingEnd(doubleQuotes).trimmed
    }
    return current
}

private func isWrapped(_ text: String) -> Bool {
    guard let first = text.first, let last = text.last else { return false }
    return (doubleQuotes.contains(first) && doubleQuotes.contains(last))
        || (first == "'" && last == "'")
        || (first == "\u{2018}" && last == "\u{2019}")
}

/// The sentences of `text`; an unfinished last one is dropped, or, when it is the only
/// one, finished with a full stop. Nil when there is nothing.
private func finishedSentences(_ text: String) -> [String]? {
    let sentences = sentenceBreak.split(text).map(\.trimmed).filter { !$0.isEmpty }
    guard let last = sentences.last else { return nil }
    if finished.contains(in: last) { return sentences }
    if sentences.count > 1 { return Array(sentences.dropLast()) }
    return [last.trimmingEnd(unfinishedEnd) + "."]
}

/// The first sentences and the last (the thing to talk about), `max` in all.
private func capSentences(_ sentences: [String], _ max: Int) -> [String] {
    if sentences.count <= max || max < 2 { return Array(sentences.prefix(Swift.max(max, 1))) }
    return Array(sentences.prefix(max - 1)) + [sentences[sentences.count - 1]]
}

/// Drops sentences before the last until the letter fits `maxChars`; one long sentence is cut at a word.
private func fitChars(_ sentences: [String], _ maxChars: Int) -> String {
    var kept = sentences
    while kept.count > 1 && kept.joined(separator: " ").kotlinLength > maxChars {
        kept = Array(kept.dropLast(2)) + [kept[kept.count - 1]]
    }
    let text = kept.joined(separator: " ")
    if text.kotlinLength <= maxChars { return text }
    let head = text.kotlinPrefix(maxChars - 1)
    let beforeSpace = head.lastIndex(of: " ").map { String(head[..<$0]) } ?? head
    return beforeSpace.trimmingEnd(unfinishedEnd) + "\u{2026}"
}
