import Testing
@testable import KioskCore

@Suite("InferenceThrottle")
struct InferenceThrottleTests {

    @Test("first attempt allowed, then denied within the interval, allowed after it")
    func window() {
        let clock = ManualClock()
        let throttle = InferenceThrottle(intervalMillis: 1_000, clock: { clock.now })
        #expect(throttle.tryAcquire())
        clock.advance(by: 999)
        #expect(!throttle.tryAcquire())
        clock.advance(by: 1)
        #expect(throttle.tryAcquire())
    }

    @Test("denied attempts do not extend the window")
    func deniedDoNotExtend() {
        let clock = ManualClock()
        let throttle = InferenceThrottle(intervalMillis: 1_000, clock: { clock.now })
        _ = throttle.tryAcquire()
        clock.advance(by: 500)
        _ = throttle.tryAcquire()
        clock.advance(by: 500)
        #expect(throttle.tryAcquire())
    }
}

@Suite("CaptureGate")
struct CaptureGateTests {
    private let clock = ManualClock()
    private let minSend: Int64 = 10_000
    private let heartbeat: Int64 = 60_000
    private let throttleInterval: Int64 = 5_000

    private func make() -> (CaptureGate, SendPolicy) {
        let clock = self.clock
        let policy = SendPolicy(minSendIntervalMillis: minSend, heartbeatIntervalMillis: heartbeat, clock: { clock.now })
        let gate = CaptureGate(throttle: InferenceThrottle(intervalMillis: throttleInterval, clock: { clock.now }), policy: policy)
        return (gate, policy)
    }

    @Test("motion starts a capture when idle; nothing starts while one is in flight")
    func inFlight() {
        let (gate, _) = make()
        #expect(gate.tryBeginOnMotion())
        #expect(gate.isInFlight)
        #expect(!gate.tryBeginOnMotion())
        gate.requestForced()
        #expect(!gate.tryBeginForced())
        gate.finish()
        #expect(gate.tryBeginForced())
    }

    @Test("a failed capture never causes an immediate retry; motion is allowed after the interval")
    func throttled() {
        let (gate, _) = make()
        #expect(gate.tryBeginOnMotion())
        gate.finish()
        #expect(!gate.tryBeginOnMotion())
        #expect(!gate.isInFlight)
        clock.advance(by: throttleInterval)
        #expect(gate.tryBeginOnMotion())
    }

    @Test("a forced capture runs only when requested, once, without using the throttle")
    func forced() {
        let (gate, _) = make()
        #expect(!gate.tryBeginForced())
        gate.requestForced()
        #expect(gate.tryBeginForced())
        gate.finish()
        #expect(!gate.tryBeginForced())
        #expect(gate.tryBeginOnMotion())
    }

    @Test("motion is blocked while the last sent caption is young, without using the throttle")
    func minSendInterval() {
        let (gate, policy) = make()
        policy.recordSent("text")
        #expect(!gate.tryBeginOnMotion())
        clock.advance(by: minSend)
        #expect(gate.tryBeginOnMotion())
    }

    @Test("a heartbeat starts only when due, bypassing the interval and throttle, and is not retried")
    func heartbeats() {
        let (gate, policy) = make()
        #expect(!gate.tryBeginHeartbeat())
        policy.recordSent("text")
        clock.advance(by: heartbeat)
        #expect(gate.tryBeginHeartbeat())
        #expect(!gate.tryBeginHeartbeat())
        gate.finish()
        #expect(!gate.tryBeginHeartbeat())
        clock.advance(by: heartbeat)
        #expect(gate.tryBeginHeartbeat())
    }

    @Test("a heartbeat waits while a caption is in flight")
    func heartbeatWaits() {
        let (gate, _) = make()
        clock.advance(by: heartbeat)
        gate.requestForced()
        #expect(gate.tryBeginForced())
        #expect(!gate.tryBeginHeartbeat())
        gate.finish()
        #expect(gate.tryBeginHeartbeat())
    }
}

@Suite("FrameTriage")
struct FrameTriageTests {
    private let clock = ManualClock()

    private func make(observed: TierLog = TierLog()) -> (FrameTriage, CaptureGate, SendPolicy) {
        let clock = self.clock
        let policy = SendPolicy(minSendIntervalMillis: 0, heartbeatIntervalMillis: 3_600_000, clock: { clock.now })
        let gate = CaptureGate(throttle: InferenceThrottle(intervalMillis: 0, clock: { clock.now }), policy: policy)
        let observers = FrameObservers(
            onFrameObserved: { observed.record("observed") },
            onMotion: { observed.record("motion") },
            onLuma: { observed.record("luma \(Int($0))") }
        )
        return (FrameTriage(gate: gate, observers: observers), gate, policy)
    }

    private func frame(_ value: Int) -> LumaFrame {
        LumaFrame(width: 4, height: 4, pixels: [UInt8](repeating: UInt8(value), count: 16))!
    }

    @Test("frames are sampled at most every 250 ms and motion starts a capture")
    func motionCapture() {
        let log = TierLog()
        let (triage, gate, _) = make(observed: log)
        #expect(triage.handle(nowMillis: 0) { frame(60) } == .skip)
        #expect(triage.handle(nowMillis: 100) { frame(200) } == .skip)
        #expect(triage.handle(nowMillis: 250) { frame(200) } == .caption(.motion))
        #expect(gate.isInFlight)
        #expect(log.names == ["observed", "luma 60", "observed", "luma 200", "motion"])
    }

    @Test("while a caption is in flight nothing is sampled and the reference starts afresh")
    func inFlightSkips() {
        let log = TierLog()
        let (triage, gate, _) = make(observed: log)
        _ = triage.handle(nowMillis: 0) { frame(60) }
        gate.requestForced()
        #expect(triage.handle(nowMillis: 10) { frame(60) } == .caption(.manual))
        var read = false
        #expect(triage.handle(nowMillis: 300) { read = true; return frame(200) } == .skip)
        #expect(!read)
        gate.finish()
        // The first frame after the caption is a new reference, not motion.
        #expect(triage.handle(nowMillis: 600) { frame(200) } == .skip)
    }

    @Test("a forced request and a due heartbeat come before sampling")
    func forcedAndHeartbeat() {
        let (triage, gate, _) = make()
        gate.requestForced()
        #expect(triage.handle(nowMillis: 0) { nil } == .caption(.manual))
        gate.finish()
        clock.advance(by: 3_600_000)
        #expect(triage.handle(nowMillis: 1) { nil } == .caption(.heartbeat))
    }

    @Test("an unreadable frame is skipped")
    func unreadable() {
        let log = TierLog()
        let (triage, _, _) = make(observed: log)
        #expect(triage.handle(nowMillis: 0) { nil } == .skip)
        #expect(log.names.isEmpty)
    }

    @Test("motion the gate refuses is still reported but not captured")
    func refusedMotion() {
        let log = TierLog()
        let blocking = SendPolicy(minSendIntervalMillis: 60_000, heartbeatIntervalMillis: 3_600_000, clock: { 0 })
        blocking.recordSent("x")
        let blockedGate = CaptureGate(throttle: InferenceThrottle(intervalMillis: 0, clock: { 0 }), policy: blocking)
        let blockedTriage = FrameTriage(gate: blockedGate, observers: FrameObservers(onMotion: { log.record("motion") }))
        _ = blockedTriage.handle(nowMillis: 0) { frame(60) }
        #expect(blockedTriage.handle(nowMillis: 250) { frame(200) } == .skip)
        #expect(log.names == ["motion"])
    }
}
