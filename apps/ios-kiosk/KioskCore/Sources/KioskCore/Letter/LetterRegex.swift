import Foundation

/// A regex for the letter's text rules, on ICU (`NSRegularExpression`): the engine Android
/// itself uses, with the same lookbehind (Swift's `Regex` has none), simple word boundaries
/// and UTF-16 positions as Kotlin's `Regex`, so the patterns port word for word. Immutable,
/// so safe to share.
struct LetterRegex: @unchecked Sendable {
    private let regex: NSRegularExpression

    /// The patterns are constants; the tests run every one of them.
    init(_ pattern: String, ignoreCase: Bool = false, dotMatchesAll: Bool = false) {
        var options: NSRegularExpression.Options = []
        if ignoreCase { options.insert(.caseInsensitive) }
        if dotMatchesAll { options.insert(.dotMatchesLineSeparators) }
        // swiftlint:disable:next force_try
        regex = try! NSRegularExpression(pattern: pattern, options: options)
    }

    /// Kotlin's `containsMatchIn`.
    func contains(in text: String) -> Bool {
        regex.firstMatch(in: text, range: Self.whole(text)) != nil
    }

    /// Kotlin's `matches`: the whole of `text` matches.
    func matchesWhole(_ text: String) -> Bool {
        wholeMatch(text) != nil
    }

    /// Kotlin's `matchEntire(text)?.groupValues?.get(group)`.
    func wholeMatchGroup(_ text: String, _ group: Int) -> String? {
        guard let match = wholeMatch(text), let range = Range(match.range(at: group), in: text) else { return nil }
        return String(text[range])
    }

    /// Kotlin's `replace(regex, replacement)` with a plain replacement.
    func replacingAll(in text: String, with replacement: String) -> String {
        regex.stringByReplacingMatches(
            in: text,
            range: Self.whole(text),
            withTemplate: NSRegularExpression.escapedTemplate(for: replacement)
        )
    }

    /// Kotlin's `split(regex)`: the pieces between the matches.
    func split(_ text: String) -> [String] {
        let nsText = text as NSString
        var pieces: [String] = []
        var start = 0
        for match in regex.matches(in: text, range: Self.whole(text)) {
            pieces.append(nsText.substring(with: NSRange(location: start, length: match.range.location - start)))
            start = match.range.location + match.range.length
        }
        pieces.append(nsText.substring(from: start))
        return pieces
    }

    /// Kotlin's `findAll(text).map { it.value }`.
    func allMatches(in text: String) -> [String] {
        let nsText = text as NSString
        return regex.matches(in: text, range: Self.whole(text)).map { nsText.substring(with: $0.range) }
    }

    /// `text` with every name of the regex quoted, like Kotlin's `Regex.escape`.
    static func escape(_ text: String) -> String {
        NSRegularExpression.escapedPattern(for: text)
    }

    private func wholeMatch(_ text: String) -> NSTextCheckingResult? {
        let whole = Self.whole(text)
        guard let match = regex.firstMatch(in: text, options: [.anchored], range: whole), match.range == whole else { return nil }
        return match
    }

    private static func whole(_ text: String) -> NSRange {
        NSRange(location: 0, length: (text as NSString).length)
    }
}

/*
 * Kotlin's string helpers the letter's text rules use, with Kotlin's meaning.
 */
extension String {
    /// Kotlin's `trim()`: without whitespace at either end.
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }

    /// Kotlin's `lines()`: split at "\r\n", "\n" and "\r".
    var kotlinLines: [String] {
        replacingOccurrences(of: "\r\n", with: "\n").replacingOccurrences(of: "\r", with: "\n")
            .split(separator: "\n", omittingEmptySubsequences: false).map(String.init)
    }

    /// Kotlin's `length`: UTF-16 units.
    var kotlinLength: Int { utf16.count }

    /// Kotlin's `take(count)` in UTF-16 units, never splitting a character.
    func kotlinPrefix(_ count: Int) -> String {
        var units = 0
        var kept = ""
        for character in self {
            let width = character.utf16.count
            if units + width > count { break }
            units += width
            kept.append(character)
        }
        return kept
    }

    /// Kotlin's `any(Char::isLetterOrDigit)`.
    var hasLetterOrDigit: Bool { contains { $0.isLetter || $0.isWholeNumber } }

    /// Without the characters of `characters` at the end (Kotlin's `trimEnd(*chars)`).
    func trimmingEnd(_ characters: Set<Character>) -> String {
        var text = self
        while let last = text.last, characters.contains(last) { text.removeLast() }
        return text
    }

    /// Without the characters of `characters` at the start (Kotlin's `trimStart(*chars)`).
    func trimmingStart(_ characters: Set<Character>) -> String {
        String(drop { characters.contains($0) })
    }

    /// Without `suffix` at the end, once (Kotlin's `removeSuffix`).
    func removingSuffix(_ suffix: String) -> String {
        hasSuffix(suffix) ? String(dropLast(suffix.count)) : self
    }
}

/// Kotlin's `sortedBy`: stable, by `key`.
func stablySorted<T, Key: Comparable>(_ items: [T], by key: (T) -> Key) -> [T] {
    items.enumerated().sorted { lhs, rhs in
        let (left, right) = (key(lhs.element), key(rhs.element))
        return left == right ? lhs.offset < rhs.offset : left < right
    }.map(\.element)
}
