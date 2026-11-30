import Foundation

/// Longest accepted name, in characters (Unicode scalars, Android's code points). Must match
/// the `name.size()` limit of `people/{personId}` in `firebase/firestore.rules`.
public let maxPersonNameLength = 20

/// Apostrophes, hyphens and spaces are allowed in a name besides letters and marks.
private let nameSeparators: Set<Unicode.Scalar> = [" ", "'", "\u{2019}", "-"]

/// The trimmed name if it is acceptable as a person's name, else nil (Android's
/// `sanitizeFaceName`): 1 to `maxPersonNameLength` characters of letters (any script, with
/// combining marks), spaces, hyphens and apostrophes, with at least one letter. The same
/// rule on every device, so a name typed on a family phone also works on the terminal.
public func sanitizePersonName(_ raw: String) -> String? {
    let name = raw.trimmingCharacters(in: .whitespacesAndNewlines)
    let scalars = name.unicodeScalars
    guard (1...maxPersonNameLength).contains(scalars.count),
          scalars.allSatisfy({ isLetter($0) || isMark($0) || nameSeparators.contains($0) }),
          scalars.contains(where: isLetter)
    else { return nil }
    return name
}

/// Names are unique regardless of case ("hana" is the same person as "Hana").
public func isSamePersonName(_ first: String, _ second: String) -> Bool {
    first.compare(second, options: .caseInsensitive) == .orderedSame
}

private func isLetter(_ scalar: Unicode.Scalar) -> Bool {
    switch scalar.properties.generalCategory {
    case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter: true
    default: false
    }
}

private func isMark(_ scalar: Unicode.Scalar) -> Bool {
    switch scalar.properties.generalCategory {
    case .nonspacingMark, .spacingMark, .enclosingMark: true
    default: false
    }
}
