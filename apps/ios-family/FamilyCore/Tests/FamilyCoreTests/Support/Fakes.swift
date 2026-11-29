import Foundation
@testable import FamilyCore

let tokyo = TimeZone(identifier: "Asia/Tokyo")!

/// Epoch millis of `hour:minute` on `day` in Tokyo.
func tokyoMillis(_ day: String, _ hour: Int, _ minute: Int) -> Int64 {
    LocalDay(day)!.millis(hour: hour, minute: minute, timeZone: tokyo)
}

func caption(_ id: String, _ millis: Int64, _ text: String = "A note", _ source: CaptionSource = .onDevice) -> CaptionEntry {
    CaptionEntry(id: id, capturedAtMillis: millis, text: text, source: source)
}

func letter(_ day: String, text: String = "A letter", writtenAt: Int64? = nil, upAt: Int64? = nil, source: CaptionSource = .onDevice) -> DailyLetter {
    DailyLetter(id: day, day: LocalDay(day)!, text: text, source: source, writtenAtMillis: writtenAt, upAtMillis: upAt)
}

func notice(_ id: String, _ millis: Int64, _ message: String = "No movement yet this morning.") -> AnomalyNotice {
    AnomalyNotice(id: id, detectedAtMillis: millis, kind: .lateWakeUp, message: message)
}

/// A thread-safe box for fakes that record calls.
final class Locked<Value>: @unchecked Sendable {
    private let lock = NSLock()
    private var value: Value

    init(_ value: Value) {
        self.value = value
    }

    func get() -> Value {
        lock.lock()
        defer { lock.unlock() }
        return value
    }

    func update(_ change: (inout Value) -> Void) {
        lock.lock()
        defer { lock.unlock() }
        change(&value)
    }
}

/// In-memory `StringStorage`.
final class MemoryStorage: StringStorage, @unchecked Sendable {
    let values: Locked<[String: String]>
    let refusesWrites: Bool

    init(_ values: [String: String] = [:], refusesWrites: Bool = false) {
        self.values = Locked(values)
        self.refusesWrites = refusesWrites
    }

    func string(forKey key: String) -> String? {
        values.get()[key]
    }

    @discardableResult
    func set(_ value: String, forKey key: String) -> Bool {
        guard !refusesWrites else { return false }
        values.update { $0[key] = value }
        return true
    }

    func removeValue(forKey key: String) {
        values.update { $0[key] = nil }
    }
}

struct FakeAuth: FamilyAuth {
    var uid = "uid-1"
    var failure: RemoteFailure?

    func currentOrAnonymousUid() async throws -> String {
        if let failure { throw failure }
        return uid
    }
}

/// A `PairingRepository` with scripted answers; records joins.
final class FakePairingRepository: PairingRepository, @unchecked Sendable {
    var codes: [String: PairingCodeRecord] = [:]
    var findFailure: RemoteFailure?
    var joinFailure: RemoteFailure?
    var joinHangs = false
    var memberships: [String: Membership] = [:]
    var membershipFailures: [String: RemoteFailure] = [:]
    let joins = Locked<[String]>([])

    func findPairingCode(_ code: String) async throws -> PairingCodeRecord? {
        if let findFailure { throw findFailure }
        return codes[code]
    }

    func joinHousehold(householdId: String, uid: String, code: String) async throws {
        if joinHangs { try await Task.sleep(nanoseconds: 10_000_000_000) }
        if let joinFailure { throw joinFailure }
        joins.update { $0.append("\(householdId)/\(uid)/\(code)") }
    }

    func membership(householdId: String, uid: String) async throws -> Membership {
        if let failure = membershipFailures[householdId] { throw failure }
        return memberships[householdId] ?? .notMember
    }
}

/// A `HomeStore` in memory.
final class MemoryHomeStore: HomeStore, @unchecked Sendable {
    let stored = Locked<[String: HomeList]>([:])

    init(_ uid: String? = nil, _ homes: HomeList = HomeList()) {
        if let uid { stored.update { $0[uid] = homes } }
    }

    func load(uid: String) -> HomeList {
        stored.get()[uid] ?? HomeList()
    }

    @discardableResult
    func save(uid: String, homes: HomeList) -> Bool {
        stored.update { $0[uid] = homes }
        return true
    }
}
