import os
import Testing
@testable import KioskCore

/// A thread-safe manual clock for `@Sendable` clock parameters.
final class ManualClock: Sendable {
    private let millis: OSAllocatedUnfairLock<Int64>

    init(_ start: Int64 = 0) {
        millis = OSAllocatedUnfairLock(initialState: start)
    }

    var now: Int64 { millis.withLock { $0 } }

    func advance(by delta: Int64) {
        millis.withLock { $0 += delta }
    }
}

@Suite("SendPolicy")
struct SendPolicyTests {
    private let minInterval: Int64 = 10 * 60 * 1_000
    private let heartbeat: Int64 = 60 * 60 * 1_000

    private func policy(_ clock: ManualClock) -> SendPolicy {
        SendPolicy(minSendIntervalMillis: minInterval, heartbeatIntervalMillis: heartbeat, clock: { clock.now })
    }

    @Test("motion capture is allowed before anything was sent")
    func allowedAtStart() {
        #expect(policy(ManualClock()).allowsMotionCapture())
    }

    @Test("motion capture is blocked while the last sent caption is young, allowed again after the interval")
    func minIntervalGate() {
        let clock = ManualClock()
        let policy = policy(clock)
        policy.recordSent("Someone seems to be reading.")
        clock.advance(by: minInterval - 1)
        #expect(!policy.allowsMotionCapture())
        clock.advance(by: 1)
        #expect(policy.allowsMotionCapture())
    }

    @Test("the last sent text is remembered")
    func lastSent() {
        let policy = policy(ManualClock())
        #expect(policy.lastSentText() == nil)
        policy.recordSent("one")
        policy.recordSent("two")
        #expect(policy.lastSentText() == "two")
    }

    @Test("heartbeat is not due right after start, due after an hour of silence")
    func heartbeatFromStart() {
        let clock = ManualClock(1_000)
        let policy = policy(clock)
        #expect(!policy.isHeartbeatDue())
        clock.advance(by: heartbeat)
        #expect(policy.isHeartbeatDue())
    }

    @Test("a send moves the heartbeat window")
    func sendMovesWindow() {
        let clock = ManualClock()
        let policy = policy(clock)
        clock.advance(by: heartbeat - 1)
        policy.recordSent("text")
        clock.advance(by: 1)
        #expect(!policy.isHeartbeatDue())
        clock.advance(by: heartbeat)
        #expect(policy.isHeartbeatDue())
    }

    @Test("a heartbeat attempt moves the window even if nothing gets sent")
    func attemptMovesWindow() {
        let clock = ManualClock()
        let policy = policy(clock)
        clock.advance(by: heartbeat)
        policy.recordHeartbeatAttempt()
        #expect(!policy.isHeartbeatDue())
    }

    @Test("a heartbeat attempt does not unblock motion gating")
    func attemptKeepsMotionGate() {
        let clock = ManualClock()
        let policy = policy(clock)
        policy.recordSent("text")
        policy.recordHeartbeatAttempt()
        #expect(!policy.allowsMotionCapture())
        #expect(policy.lastSentText() == "text")
    }
}
