import Foundation

/// One note from home: a single sentence about a moment, written by AI on the home terminal
/// (or in the cloud). Text only.
public struct CaptionEntry: Equatable, Hashable, Sendable, Identifiable {
    public let id: String
    /// Epoch milliseconds, the home terminal's capture time.
    public let capturedAtMillis: Int64
    public let text: String
    public let source: CaptionSource

    public init(id: String, capturedAtMillis: Int64, text: String, source: CaptionSource) {
        self.id = id
        self.capturedAtMillis = capturedAtMillis
        self.text = text
        self.source = source
    }
}

/// A time field of a document as epoch millis: a `Date` (the Firestore adapter turns
/// timestamps into dates) or nothing.
public func millisOrNil(_ value: Any?) -> Int64? {
    (value as? Date)?.millis
}

/// One caption document as an entry, or nil when it cannot be shown (missing or blank text,
/// missing or wrongly typed capturedAt).
public func captionEntryOrNil(id: String, data: [String: Any]) -> CaptionEntry? {
    guard let text = trimmedOrNil(data[CaptionFields.text] as? String),
          let capturedAt = millisOrNil(data[CaptionFields.capturedAt])
    else { return nil }
    return CaptionEntry(id: id, capturedAtMillis: capturedAt, text: text, source: CaptionSource(wire: data[CaptionFields.source]))
}
