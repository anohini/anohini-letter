import os

public let lateWakeUpCheckIntervalMillis: Int64 = 60_000

/// Checks the rule once per `checkIntervalMillis` while the household is ready and writes
/// at most one late wake-up notice per local day (port of Android's `LateWakeUpMonitor`).
/// A failed write is retried at the next check. The written day is remembered in memory;
/// after a restart the fixed document ID makes a repeated write harmless.
public final class LateWakeUpMonitor: Sendable {
    private let rule: LateWakeUpRule
    private let motion: @Sendable () -> MotionSnapshot
    private let writer: any NoticeWriter
    private let clock: @Sendable () -> Int64
    private let sleep: @Sendable (Int64) async throws -> Void
    private let checkIntervalMillis: Int64
    private let onFailure: @Sendable (any Error) -> Void
    private let lastWrittenDate = OSAllocatedUnfairLock<LocalDate?>(initialState: nil)

    public init(
        rule: LateWakeUpRule,
        motion: @escaping @Sendable () -> MotionSnapshot,
        writer: any NoticeWriter,
        clock: @escaping @Sendable () -> Int64 = { currentTimeMillis() },
        sleep: @escaping @Sendable (Int64) async throws -> Void = { try await Task.sleep(for: .milliseconds($0)) },
        checkIntervalMillis: Int64 = lateWakeUpCheckIntervalMillis,
        onFailure: @escaping @Sendable (any Error) -> Void = { _ in }
    ) {
        self.rule = rule
        self.motion = motion
        self.writer = writer
        self.clock = clock
        self.sleep = sleep
        self.checkIntervalMillis = checkIntervalMillis
        self.onFailure = onFailure
    }

    /// Runs until its task is cancelled.
    public func run(householdId: String) async {
        while !Task.isCancelled {
            await checkOnce(householdId: householdId)
            do { try await sleep(checkIntervalMillis) } catch { return }
        }
    }

    func checkOnce(householdId: String) async {
        let now = clock()
        let seen = motion()
        let written = lastWrittenDate.withLock { $0 }
        guard let date = rule.dueDate(
            nowMillis: now,
            observingSinceMillis: seen.observingSinceMillis,
            lastMotionAtMillis: seen.lastMotionAtMillis,
            lastWrittenDate: written
        ) else { return }
        let notice = AnomalyNotice(id: lateWakeUpNoticeId(date), detectedAtMillis: now, kind: .lateWakeUp, message: lateWakeUpMessage)
        do {
            try await writer.write(householdId: householdId, notice: notice)
            lastWrittenDate.withLock { $0 = date }
        } catch {
            if !Task.isCancelled { onFailure(error) }
        }
    }
}
