import Foundation

/// `raw` trimmed, or nil when it is nil or blank (a name to remember, a note read back).
public func trimmedOrNil(_ raw: String?) -> String? {
    guard let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines), !trimmed.isEmpty else { return nil }
    return trimmed
}

/// `raw` on one line (line breaks become spaces), at most `max` UTF-16 units (as Kotlin's
/// `length`, which the Android app limits by), never ending in half a character.
public func limitOneLine(_ raw: String, max: Int) -> String {
    let oneLine = raw
        .replacingOccurrences(of: "\r\n", with: " ")
        .replacingOccurrences(of: "\n", with: " ")
        .replacingOccurrences(of: "\r", with: " ")
    guard oneLine.utf16.count > max else { return oneLine }
    var result = ""
    var used = 0
    for character in oneLine {
        let width = character.utf16.count
        guard used + width <= max else { break }
        result.append(character)
        used += width
    }
    return result
}
