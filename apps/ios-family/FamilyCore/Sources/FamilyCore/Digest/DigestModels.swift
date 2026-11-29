import Foundation

/// "This week", written in the cloud from caption text (`digests/{weekId}`). Android: `core/WeeklyDigest`.
public struct WeeklyDigest: Sendable, Equatable {
    public let weekStartMillis: Int64
    public let summaryText: String
    public let captionCount: Int

    public init(weekStartMillis: Int64, summaryText: String, captionCount: Int) {
        self.weekStartMillis = weekStartMillis
        self.summaryText = summaryText
        self.captionCount = captionCount
    }
}

/// Firestore access for the weekly digest. Implementations throw only `RemoteFailure`.
public protocol DigestRepository: Sendable {
    /// `digests/{weekId}`, or nil when it does not exist yet.
    func find(householdId: String, weekId: String) async throws -> WeeklyDigest?

    /// Captions captured at or after `sinceMillis` (text, time, and source only).
    func captionsSince(householdId: String, sinceMillis: Int64) async throws -> [CaptionEntry]

    /// Creates `digests/{weekId}`; denied if it already exists (the rules allow no update).
    func create(householdId: String, weekId: String, digest: WeeklyDigest) async throws
}

/// The cloud model that writes the summary from caption text.
public protocol DigestWriter: Sendable {
    /// The model's reply, or nil if it returned no text.
    func write(_ prompt: String) async throws -> String?
}
