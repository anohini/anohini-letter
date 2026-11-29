import Foundation

/// Same limit as the `captions` security rule (counted in UTF-16 units, like Android).
public let maxCaptionTextChars = 280

/// Lazily matches up to the first '.', '!' or '?' that ends a sentence.
nonisolated(unsafe) private let firstSentence = #/^(.*?[.!?])(?=\s|$)/#
nonisolated(unsafe) private let whitespaceRun = #/\s+/#

/// Normalizes raw model output into one timeline sentence (port of Android's `cleanCaption`).
///
/// Trims, collapses all whitespace (including newlines) to single spaces, keeps only the
/// first sentence, removes asides about clothing or appearance (`withoutAppearance`), and
/// returns nil when nothing meaningful remains. Whether the caption may be kept at all is
/// `isOffLimitsCaption`.
public func cleanCaption(_ raw: String?) -> String? {
    guard let raw else { return nil }
    let collapsed = String(raw.trimmingCharacters(in: .whitespacesAndNewlines).replacing(whitespaceRun, with: " "))
    let sentence = withoutAppearance(collapsed.firstMatch(of: firstSentence).map { String($0.output.1) } ?? collapsed)
    return sentence.contains(where: { $0.isLetter || $0.isWholeNumber }) ? sentence : nil
}

/// Cuts text to the rule limit without splitting a surrogate pair.
public func captionTextForUpload(_ text: String) -> String {
    guard text.utf16.count > maxCaptionTextChars else { return text }
    var kept = String.UnicodeScalarView()
    var units = 0
    for scalar in text.unicodeScalars {
        let width = scalar.utf16.count
        if units + width > maxCaptionTextChars { break }
        units += width
        kept.append(scalar)
    }
    return String(kept)
}
