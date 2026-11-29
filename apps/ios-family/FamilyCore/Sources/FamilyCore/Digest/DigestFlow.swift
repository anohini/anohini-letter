import Foundation

public enum DigestOutcome: Sendable, Equatable {
    case ready(WeeklyDigest)
    /// Not written yet for this week.
    case missing
    /// No notes this week, so the model was not called.
    case notEnoughNotes
    case failed(RemoteErrorKind)
}

private struct EmptySummaryError: Error {}

/// "This week" digest: reads the stored one, or writes it in the cloud from this week's
/// caption text and stores it. Never throws. Android: `digest/DigestFlow.kt`.
public struct DigestFlow: Sendable {
    private let repository: any DigestRepository
    private let writer: any DigestWriter
    private let clock: @Sendable () -> Int64
    private let timeZone: @Sendable () -> TimeZone

    public init(
        repository: any DigestRepository,
        writer: any DigestWriter,
        clock: @escaping @Sendable () -> Int64 = { currentTimeMillis() },
        timeZone: @escaping @Sendable () -> TimeZone = { TimeZone.current }
    ) {
        self.repository = repository
        self.writer = writer
        self.clock = clock
        self.timeZone = timeZone
    }

    public func load(householdId: String) async -> DigestOutcome {
        await outcome {
            let week = currentWeek(nowMillis: clock(), timeZone: timeZone())
            return try await repository.find(householdId: householdId, weekId: week.id).map { .ready($0) } ?? .missing
        }
    }

    public func write(householdId: String) async -> DigestOutcome {
        await outcome {
            let now = clock()
            let zone = timeZone()
            let week = currentWeek(nowMillis: now, timeZone: zone)
            let all = try await repository.captionsSince(householdId: householdId, sinceMillis: week.startMillis)
            let captions = selectDigestCaptions(all, weekStartMillis: week.startMillis, nowMillis: now)
            if captions.isEmpty { return .notEnoughNotes }
            guard let summary = cleanDigestSummary(try await writer.write(buildDigestPrompt(captions, timeZone: zone))) else {
                throw EmptySummaryError()
            }
            let digest = WeeklyDigest(weekStartMillis: week.startMillis, summaryText: summary, captionCount: captions.count)
            return .ready(try await save(householdId: householdId, weekId: week.id, digest: digest))
        }
    }

    /// If another family phone saved this week's digest first, that one is shown.
    private func save(householdId: String, weekId: String, digest: WeeklyDigest) async throws -> WeeklyDigest {
        do {
            try await repository.create(householdId: householdId, weekId: weekId, digest: digest)
            return digest
        } catch {
            guard error.remoteFailure.kind == .denied,
                  let theirs = try await repository.find(householdId: householdId, weekId: weekId)
            else { throw error }
            return theirs
        }
    }

    private func outcome(_ block: () async throws -> DigestOutcome) async -> DigestOutcome {
        do {
            return try await block()
        } catch {
            return .failed(error.remoteFailure.kind)
        }
    }
}
