import Foundation
@testable import FamilyCore

/// Android's `FakeDigestRepository`. Tests run one call at a time, so the lock only satisfies Sendable.
final class FakeDigestRepository: DigestRepository, @unchecked Sendable {
    private let lock = NSLock()
    /// "householdId/weekId" to digest.
    private var _digests: [String: WeeklyDigest] = [:]
    private var _captionQueries: [Int64] = []
    private var _created: [(String, String, WeeklyDigest)] = []

    var captions: [CaptionEntry] = []
    var findFailure: (any Error)?
    var createFailure: (any Error)?
    /// Simulates another phone having written the digest just before us.
    var digestAfterCreateFailure: WeeklyDigest?

    var captionQueries: [Int64] { lock.withLock { _captionQueries } }
    var created: [(String, String, WeeklyDigest)] { lock.withLock { _created } }

    func digest(_ householdId: String, _ weekId: String) -> WeeklyDigest? {
        lock.withLock { _digests["\(householdId)/\(weekId)"] }
    }

    func store(_ digest: WeeklyDigest, householdId: String, weekId: String) {
        lock.withLock { _digests["\(householdId)/\(weekId)"] = digest }
    }

    func find(householdId: String, weekId: String) async throws -> WeeklyDigest? {
        try lock.withLock {
            if let findFailure { throw findFailure }
            return _digests["\(householdId)/\(weekId)"]
        }
    }

    func captionsSince(householdId: String, sinceMillis: Int64) async throws -> [CaptionEntry] {
        lock.withLock {
            _captionQueries.append(sinceMillis)
            return captions
        }
    }

    func create(householdId: String, weekId: String, digest: WeeklyDigest) async throws {
        try lock.withLock {
            if let createFailure {
                if let theirs = digestAfterCreateFailure { _digests["\(householdId)/\(weekId)"] = theirs }
                throw createFailure
            }
            _created.append((householdId, weekId, digest))
            _digests["\(householdId)/\(weekId)"] = digest
        }
    }
}

/// Android's `FakeDigestWriter`.
final class FakeDigestWriter: DigestWriter, @unchecked Sendable {
    private let lock = NSLock()
    private var _prompts: [String] = []
    var reply: String? = "The home seems calm this week."
    var failure: (any Error)?

    var prompts: [String] { lock.withLock { _prompts } }

    func write(_ prompt: String) async throws -> String? {
        try lock.withLock {
            _prompts.append(prompt)
            if let failure { throw failure }
            return reply
        }
    }
}

let digestZone = TimeZone(identifier: "Asia/Tokyo")!

/// Epoch millis of a November 2026 wall-clock time in Tokyo.
func digestTokyoMillis(_ day: Int, _ hour: Int, _ minute: Int, month: Int = 11, year: Int = 2026) -> Int64 {
    LocalDay(year: year, month: month, day: day)!.millis(hour: hour, minute: minute, timeZone: digestZone)
}
