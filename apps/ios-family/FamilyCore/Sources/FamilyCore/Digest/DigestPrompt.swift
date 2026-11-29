import Foundation

/*
 * The weekly digest's request: this week's notes, thinned, in one prompt with fixed rules;
 * and its response, trimmed and capped. Word for word Android's `digest/DigestPrompt.kt`.
 */

/// At most this many notes go into one prompt; more are thinned evenly.
public let maxDigestCaptions = 300

/// Below this many notes the model is told the week has only a few.
public let fewNotesThreshold = 10

/// Same limit as the `summary` field in the security rules.
public let maxSummaryLength = 2000

private let digestRules = """
    You write a short weekly summary for a family, based only on the notes below.
    Each note is one sentence a home terminal wrote about a moment in a living room.
    Rules:
    - Write in English, in 2 to 4 short sentences (under 80 words) of plain prose. No lists, no headings.
    - Give the overall rhythm, not a list of each moment.
    - Describe the rhythm of the week: when the home seemed active or quiet, and any notable changes between days.
    - Never assert. Use soft wording such as "seems" or "appears".
    - Never make medical, health, or safety judgments, and never give advice.
    - Never mention medical equipment, care facilities, hospitals, or illness, even if a note does.
    - Never guess names or ages, and do not describe what anyone looks like.
    - If the notes are sparse, say so gently.
    - Use only what the notes say. Do not invent events.
    """

nonisolated(unsafe) private let anyWhitespace = try! Regex("\\s+")

/// This week's captions for the digest: captured in [`weekStartMillis`, `nowMillis`], oldest first,
/// thinned evenly to at most `maxCount` (first and last kept).
public func selectDigestCaptions(
    _ captions: [CaptionEntry],
    weekStartMillis: Int64,
    nowMillis: Int64,
    maxCount: Int = maxDigestCaptions
) -> [CaptionEntry] {
    let inWeek = captions
        .filter { $0.capturedAtMillis >= weekStartMillis && $0.capturedAtMillis <= nowMillis }
        .sorted { $0.capturedAtMillis < $1.capturedAtMillis }
    if inWeek.count <= maxCount || maxCount < 2 { return Array(inWeek.prefix(max(maxCount, 0))) }
    let lastIndex = inWeek.count - 1
    return (0..<maxCount).map { i in inWeek[i * lastIndex / (maxCount - 1)] }
}

/// The full prompt: rules, the note count, and one "Mon 07:05 - text" line per note.
public func buildDigestPrompt(_ captions: [CaptionEntry], timeZone: TimeZone) -> String {
    let formatter = noteTimeFormatter(timeZone)
    let notes = captions.map { caption in
        let text = caption.text.replacing(anyWhitespace, with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
        return "\(formatter.string(from: Date(millis: caption.capturedAtMillis))) - \(text)"
    }.joined(separator: "\n")
    let fewNotes = captions.count < fewNotesThreshold
        ? "\nThere are only a few notes this week, so mention that the picture is partial."
        : ""
    return "\(digestRules)\n\nNotes this week: \(captions.count)\(fewNotes)\n\(notes)"
}

/// Trimmed and capped to ``maxSummaryLength`` (UTF-16 units, as on Android, never splitting a
/// character); nil when the model returned nothing usable.
public func cleanDigestSummary(_ raw: String?) -> String? {
    guard let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines) else { return nil }
    let capped = prefixWithinUTF16(trimmed, limit: maxSummaryLength).trimmingCharacters(in: .whitespacesAndNewlines)
    return capped.isEmpty ? nil : capped
}

private func prefixWithinUTF16(_ text: String, limit: Int) -> String {
    if text.utf16.count <= limit { return text }
    var units = 0
    let kept = text.prefix { character in
        units += character.utf16.count
        return units <= limit
    }
    return String(kept)
}

/// UI and prompt text are English only, so the formatter is pinned to en_US_POSIX.
private func noteTimeFormatter(_ timeZone: TimeZone) -> DateFormatter {
    let formatter = DateFormatter()
    formatter.locale = Locale(identifier: "en_US_POSIX")
    formatter.timeZone = timeZone
    formatter.dateFormat = "EEE HH:mm"
    return formatter
}
