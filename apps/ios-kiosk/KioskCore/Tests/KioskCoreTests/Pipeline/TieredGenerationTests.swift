import os
import Testing
@testable import KioskCore

/// Records which tiers ran, in order.
final class TierLog: Sendable {
    private let entries = OSAllocatedUnfairLock(initialState: [String]())

    var names: [String] { entries.withLock { $0 } }

    func record(_ name: String) {
        entries.withLock { $0.append(name) }
    }
}

@Suite("TierCooldown")
struct TierCooldownTests {

    @Test("a failed tier cools down for the cooldown period")
    func coolsDown() {
        let clock = ManualClock()
        let cooldown = TierCooldown(cooldownMillis: 1_000, clock: { clock.now })
        #expect(!cooldown.isCoolingDown("a"))
        cooldown.markFailed("a")
        #expect(cooldown.isCoolingDown("a"))
        #expect(!cooldown.isCoolingDown("b"))
        clock.advance(by: 999)
        #expect(cooldown.isCoolingDown("a"))
        clock.advance(by: 1)
        #expect(!cooldown.isCoolingDown("a"))
    }

    @Test("success and clear forget failures")
    func forgets() {
        let cooldown = TierCooldown(clock: { 0 })
        cooldown.markFailed("a")
        cooldown.markSucceeded("a")
        #expect(!cooldown.isCoolingDown("a"))
        cooldown.markFailed("a")
        cooldown.markFailed("b")
        cooldown.clear()
        #expect(!cooldown.isCoolingDown("a") && !cooldown.isCoolingDown("b"))
    }

    @Test("the default cooldown is thirty minutes")
    func defaultCooldown() {
        #expect(onDeviceTierCooldownMillis == 30 * 60 * 1_000)
    }
}

@Suite("TieredGeneration")
struct TieredGenerationTests {
    private let clock = ManualClock()

    private func tier(_ name: String, onDevice: Bool, log: TierLog, result: Result<String, TestFailure>) -> GenerationTier<String> {
        GenerationTier(name: name, onDevice: onDevice) {
            log.record(name)
            return try result.get()
        }
    }

    @Test("the first success wins and later tiers are not tried")
    func firstSuccess() async throws {
        let log = TierLog()
        let runner = TieredGeneration(cooldown: TierCooldown(clock: { 0 }))
        let result = try await runner.run([
            tier("device", onDevice: true, log: log, result: .success("on device")),
            tier("cloud", onDevice: false, log: log, result: .success("cloud"))
        ])
        #expect(result == "on device")
        #expect(log.names == ["device"])
    }

    @Test("a failing on-device tier falls through, is reported and cools down")
    func fallsThrough() async throws {
        let log = TierLog()
        let failures = TierLog()
        let cooldown = TierCooldown(clock: { 0 })
        let runner = TieredGeneration(cooldown: cooldown) { name, _ in failures.record(name) }
        let tiers = [
            tier("device", onDevice: true, log: log, result: .failure(TestFailure(message: "busy"))),
            tier("cloud", onDevice: false, log: log, result: .success("cloud"))
        ]
        #expect(try await runner.run(tiers) == "cloud")
        #expect(failures.names == ["device"])
        #expect(cooldown.isCoolingDown("device"))

        // While cooling down the on-device tier is skipped.
        #expect(try await runner.run(tiers) == "cloud")
        #expect(log.names == ["device", "cloud", "cloud"])
    }

    @Test("cloud failures never cool down")
    func cloudNeverCools() async {
        let cooldown = TierCooldown(clock: { 0 })
        let runner = TieredGeneration(cooldown: cooldown)
        let tiers = [tier("cloud", onDevice: false, log: TierLog(), result: .failure(TestFailure(message: "offline")))]
        await #expect(throws: TestFailure(message: "offline")) { try await runner.run(tiers) }
        #expect(!cooldown.isCoolingDown("cloud"))
    }

    @Test("when every tier is cooling down all are tried anyway")
    func allCooling() async throws {
        let log = TierLog()
        let cooldown = TierCooldown(clock: { 0 })
        cooldown.markFailed("device")
        let runner = TieredGeneration(cooldown: cooldown)
        let result = try await runner.run([tier("device", onDevice: true, log: log, result: .success("ok"))])
        #expect(result == "ok")
        #expect(!cooldown.isCoolingDown("device"))
    }

    @Test("the last error is thrown when every tier fails")
    func lastError() async {
        let runner = TieredGeneration(cooldown: TierCooldown(clock: { 0 }))
        let log = TierLog()
        await #expect(throws: TestFailure(message: "second")) {
            try await runner.run([
                tier("device", onDevice: true, log: log, result: .failure(TestFailure(message: "first"))),
                tier("cloud", onDevice: false, log: log, result: .failure(TestFailure(message: "second")))
            ])
        }
    }

    @Test("no tiers is an error")
    func noTiers() async {
        let runner = TieredGeneration(cooldown: TierCooldown(clock: { 0 }))
        await #expect(throws: NoGenerationTierError.self) { try await runner.run([GenerationTier<String>]()) }
    }

    @Test("cancellation is rethrown and never cools a tier down")
    func cancellation() async {
        let cooldown = TierCooldown(clock: { 0 })
        let log = TierLog()
        let runner = TieredGeneration(cooldown: cooldown)
        let tiers = [
            GenerationTier<String>(name: "device", onDevice: true) {
                log.record("device")
                throw CancellationError()
            },
            tier("cloud", onDevice: false, log: log, result: .success("cloud"))
        ]
        await #expect(throws: CancellationError.self) { try await runner.run(tiers) }
        #expect(!cooldown.isCoolingDown("device"))
        #expect(log.names == ["device"])
    }
}
