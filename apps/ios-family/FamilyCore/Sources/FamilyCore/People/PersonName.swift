import Foundation

/*
 * A person's name (`people/{id}.name`), as the kiosk takes it (Android kiosk `FaceName.kt`):
 * the name is used in the kiosk's on-device note prompt and on its face collage, so it is
 * kept to plain letters. The same name is unique in a home whatever its case.
 */

/// The longest name, in characters (code points); the rules' 20.
public let maxPersonNameLength = 20

/// Compiled once; `NSRegularExpression` is immutable and safe to share.
private struct NamePatterns: @unchecked Sendable {
    /// Letters (any script, with combining marks), spaces, hyphens and apostrophes only.
    let allowed: NSRegularExpression
    let hasLetter: NSRegularExpression

    static let shared = NamePatterns()

    private init() {
        // The patterns are constants; a failure here is a programming error caught by the tests.
        // swiftlint:disable force_try
        allowed = try! NSRegularExpression(pattern: "^[\\p{L}\\p{M} '\u{2019}-]+$")
        hasLetter = try! NSRegularExpression(pattern: "\\p{L}")
        // swiftlint:enable force_try
    }
}

/// The trimmed name when it can be a person's name, else nil (kiosk `sanitizeFaceName`):
/// 1 to ``maxPersonNameLength`` characters of letters, spaces, hyphens and apostrophes, with
/// at least one letter.
public func personNameOrNil(_ raw: String) -> String? {
    let name = raw.trimmingCharacters(in: .whitespacesAndNewlines)
    let range = NSRange(name.startIndex..., in: name)
    let patterns = NamePatterns.shared
    guard (1...maxPersonNameLength).contains(name.unicodeScalars.count),
          patterns.allowed.firstMatch(in: name, range: range)?.range == range,
          patterns.hasLetter.firstMatch(in: name, range: range) != nil
    else { return nil }
    return name
}

/// Names are the same person whatever their case ("ken" is "Ken"), as on the kiosk.
public func isSamePersonName(_ first: String, _ second: String) -> Bool {
    first.compare(second, options: .caseInsensitive) == .orderedSame
}

/// The name field as typed: one line, at most ``maxPersonNameLength`` characters (code
/// points, so a name of accented letters is not cut short).
public func personNameInput(_ raw: String) -> String {
    let oneLine = raw.components(separatedBy: .newlines).joined(separator: " ")
    var scalars = 0
    return String(oneLine.prefix { character in
        scalars += character.unicodeScalars.count
        return scalars <= maxPersonNameLength
    })
}
