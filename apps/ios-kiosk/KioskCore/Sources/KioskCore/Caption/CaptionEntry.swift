import Foundation

/// The processing route shown to the family. Raw values are the Firestore `source` strings.
public enum CaptionSource: String, Sendable, CaseIterable {
    case onDevice = "ON_DEVICE"
    case inCloud = "IN_CLOUD"
}

/// One caption: a single sentence about a moment at home, written by AI.
public struct CaptionEntry: Equatable, Sendable {
    public let id: String
    /// Epoch milliseconds, device local time at capture.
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

/// A cleaned, single-sentence caption and the route that produced it.
public struct CaptionResult: Equatable, Sendable {
    public let text: String
    public let source: CaptionSource

    public init(text: String, source: CaptionSource) {
        self.text = text
        self.source = source
    }

    public func toEntry(id: String, capturedAtMillis: Int64) -> CaptionEntry {
        CaptionEntry(id: id, capturedAtMillis: capturedAtMillis, text: text, source: source)
    }
}

/// Thrown when the model returned nothing usable as a caption.
public struct EmptyCaptionError: Error, LocalizedError {
    public init() {}

    public var errorDescription: String? {
        "The model returned an empty caption."
    }
}

/// Thrown when a caption was written but may not be kept (`isOffLimitsCaption`): it is
/// treated as no caption, so nothing is sent. Never carries the text.
public struct DroppedCaptionError: Error, LocalizedError {
    public init() {}

    public var errorDescription: String? {
        "The caption was dropped: it mentioned appearance or a private scene."
    }
}
