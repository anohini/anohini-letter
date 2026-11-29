/*
 * A home's own settings, apart from its notes (owner, 2026-11-29: "Why is the face/character
 * setting under All notes? It is not a note."): one felt sheet per home, opened by a
 * long-press on the home's tab or the felt dots at the end of the tab row. "All notes" keeps
 * only notes and the weekly digest.
 */

/// The parts of a home's sheet, top to bottom.
public enum HomeSheetPart: Hashable, Sendable {
    /// The home's name, as a small felt name patch (no heading).
    case name
    case rename
    /// The picture character: make, change or remove it (with its consent step).
    case character
    /// "Remove this home" (asks first).
    case remove
}

/// The sheet's parts; the picture character only where the app offers one.
public func homeSheetParts(hasCharacter: Bool) -> [HomeSheetPart] {
    [.name, .rename] + (hasCharacter ? [.character] : []) + [.remove]
}

/// The parts of a home's "All notes" fold, top to bottom.
public enum FoldPart: Hashable, Sendable {
    /// Today's notes that are not among the moments.
    case notes
    /// The weekly digest card.
    case digest
}

/// The fold's parts; the digest only where the app offers one.
public func foldParts(hasDigest: Bool) -> [FoldPart] {
    [.notes] + (hasDigest ? [.digest] : [])
}

/// The home whose sheet the felt dots open: the shown home; none on "All".
public func settingsHomeId(shown: HomeTab?) -> String? {
    guard case let .home(householdId) = shown else { return nil }
    return householdId
}

/// What VoiceOver says for the felt dots: "Home settings, Mom".
public func homeSettingsLabel(_ homeLabel: String) -> String {
    "Home settings, \(homeLabel)"
}
