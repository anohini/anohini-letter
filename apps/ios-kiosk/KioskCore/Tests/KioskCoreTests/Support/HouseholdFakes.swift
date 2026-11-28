import Foundation
@testable import KioskCore

struct TestFailure: Error, LocalizedError, Equatable {
    let message: String

    var errorDescription: String? { message }
}

@MainActor
final class FakeAuth: KioskAuth {
    var uid: String
    var failuresLeft: Int
    private(set) var calls = 0

    init(uid: String = "kiosk-uid", failuresLeft: Int = 0) {
        self.uid = uid
        self.failuresLeft = failuresLeft
    }

    func currentOrAnonymousUid() async throws -> String {
        calls += 1
        if failuresLeft > 0 {
            failuresLeft -= 1
            throw TestFailure(message: "sign-in failed")
        }
        return uid
    }
}

@MainActor
final class FakeStore: HouseholdIdStore {
    private var stored: StoredHousehold?
    private(set) var saved: [StoredHousehold] = []

    init(stored: StoredHousehold? = nil) {
        self.stored = stored
    }

    func load() -> StoredHousehold? { stored }

    func save(_ household: StoredHousehold) {
        stored = household
        saved.append(household)
    }
}

/// Like Android's FakeRepository; the family count behaves like a StateFlow (the current
/// value is emitted on subscribe).
@MainActor
final class FakeRepository: HouseholdRepository {
    var takenCodes: Set<String>
    private(set) var createdHouseholds: [String] = []
    private(set) var createdCodes: [PairingCode] = []
    private(set) var deletedCodes: [String] = []
    private(set) var subscriptions = 0
    private var familyCount: Int
    private var listeners: [AsyncThrowingStream<Int, any Error>.Continuation] = []

    init(takenCodes: Set<String> = [], familyCount: Int = 0) {
        self.takenCodes = takenCodes
        self.familyCount = familyCount
    }

    func createHousehold(kioskUid: String) async throws -> String {
        createdHouseholds.append(kioskUid)
        return "household-\(createdHouseholds.count)"
    }

    func createPairingCode(householdId: String, kioskUid: String, code: PairingCode) async throws -> Bool {
        if takenCodes.contains(code.code) { return false }
        createdCodes.append(code)
        return true
    }

    func deletePairingCode(_ code: String) {
        deletedCodes.append(code)
    }

    func familyMemberCount(householdId: String) -> AsyncThrowingStream<Int, any Error> {
        let (stream, continuation) = AsyncThrowingStream.makeStream(of: Int.self, throwing: (any Error).self)
        continuation.yield(familyCount)
        listeners.append(continuation)
        subscriptions += 1
        return stream
    }

    func setFamilyCount(_ count: Int) {
        familyCount = count
        listeners.forEach { $0.yield(count) }
    }

    func failListeners(with error: any Error) {
        listeners.forEach { $0.finish(throwing: error) }
        listeners = []
    }
}

/// A manual clock: `sleep` suspends until `advance` moves time past its wake-up instant.
@MainActor
final class FakeTime {
    private struct Sleeper {
        let wakeAt: Int64
        let continuation: CheckedContinuation<Void, any Error>
    }

    private(set) var now: Int64
    private var sleepers: [Int: Sleeper] = [:]
    private var nextId = 0

    init(now: Int64 = 1_700_000_000_000) {
        self.now = now
    }

    /// Delays of the sleeps still pending, relative to now, ascending.
    var pendingDelays: [Int64] {
        sleepers.values.map { $0.wakeAt - now }.sorted()
    }

    func sleep(_ millis: Int64) async throws {
        guard millis > 0 else {
            await Task.yield()
            try Task.checkCancellation()
            return
        }
        nextId += 1
        let id = nextId
        let wakeAt = now + millis
        try await withTaskCancellationHandler {
            try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, any Error>) in
                MainActor.assumeIsolated {
                    if Task.isCancelled {
                        continuation.resume(throwing: CancellationError())
                    } else {
                        sleepers[id] = Sleeper(wakeAt: wakeAt, continuation: continuation)
                    }
                }
            }
        } onCancel: {
            Task { @MainActor in self.cancelSleeper(id) }
        }
    }

    func advance(by millis: Int64) {
        now += millis
        let due = sleepers.filter { $0.value.wakeAt <= now }.sorted { $0.value.wakeAt < $1.value.wakeAt }
        for (id, sleeper) in due {
            sleepers.removeValue(forKey: id)
            sleeper.continuation.resume()
        }
    }

    private func cancelSleeper(_ id: Int) {
        sleepers.removeValue(forKey: id)?.continuation.resume(throwing: CancellationError())
    }
}

/// Codes "000001", "000002", ... in order, valid for the standard TTL.
@MainActor
final class CodeSequence {
    private var issued = 0

    func next(nowMillis: Int64) -> PairingCode {
        issued += 1
        guard let code = PairingCode(code: formatPairingCode(issued), expiresAtMillis: nowMillis + pairingCodeTTLMillis) else {
            preconditionFailure("CodeSequence produced an invalid code")
        }
        return code
    }
}

@MainActor
final class FailureLog {
    private(set) var messages: [String] = []

    func record(_ message: String, _ error: any Error) {
        messages.append("\(message): \(error.localizedDescription)")
    }
}

/// A HouseholdSession wired to fakes, plus start/stop.
@MainActor
final class SessionHarness {
    let auth: FakeAuth
    let store: FakeStore
    let repository: FakeRepository
    let time = FakeTime()
    let codes = CodeSequence()
    let failures = FailureLog()
    let session: HouseholdSession
    private var runTask: Task<Void, Never>?

    init(auth: FakeAuth = FakeAuth(), store: FakeStore = FakeStore(), repository: FakeRepository = FakeRepository()) {
        self.auth = auth
        self.store = store
        self.repository = repository
        let time = self.time
        let codes = self.codes
        let failures = self.failures
        session = HouseholdSession(
            auth: auth,
            repository: repository,
            store: store,
            clock: { time.now },
            sleep: { millis in try await time.sleep(millis) },
            newCode: { codes.next(nowMillis: $0) },
            onFailure: { message, error in failures.record(message, error) }
        )
    }

    var state: HouseholdState { session.state }

    func start() {
        let session = self.session
        runTask = Task { await session.run() }
    }

    func stop() async {
        runTask?.cancel()
        await runTask?.value
        await settle()
    }
}

/// Lets other main-actor tasks run.
@MainActor
func settle(_ rounds: Int = 50) async {
    for _ in 0..<rounds { await Task.yield() }
}

/// Yields until `condition` holds (or gives up), returning whether it held.
@MainActor
func eventually(_ rounds: Int = 2_000, _ condition: () -> Bool) async -> Bool {
    for _ in 0..<rounds {
        if condition() { return true }
        await Task.yield()
    }
    return condition()
}
