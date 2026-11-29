import Foundation
import Observation

public let defaultHouseholdRetryDelaysMillis: [Int64] = [5_000, 30_000, 120_000, 300_000]

/// "Show pairing code" closes by itself after this long.
public let extraPairingTimeoutMillis: Int64 = 10 * 60 * 1_000

/// An open "Show pairing code" request: closes when the family count rises above `baselineCount`.
struct ExtraPairingRequest: Equatable {
    let baselineCount: Int
    let untilMillis: Int64
}

/// Kiosk side of household pairing (port of Android's `HouseholdSession`): sign in, find
/// or create the household, and keep a live pairing code on screen until a family member
/// joins.
///
/// "Show pairing code" (`requestExtraPairing`) shows a fresh code even after a family
/// member joined, until `dismissExtraPairing` (Done), `extraPairingTimeoutMillis`, or a new
/// family member joins, whichever comes first.
///
/// `run()` runs until its task is cancelled; failures are reported in `state` and retried
/// with backoff. Captioning never depends on this class.
@MainActor
@Observable
public final class HouseholdSession {
    public internal(set) var state = HouseholdState() {
        didSet {
            guard let id = state.householdId, id != oldValue.householdId else { return }
            householdIdListeners.values.forEach { $0.yield(id) }
        }
    }

    /// Listeners of `householdIds()`.
    @ObservationIgnored private var householdIdListeners: [Int: AsyncStream<String>.Continuation] = [:]
    @ObservationIgnored private var nextListenerId = 0

    let auth: any KioskAuth
    let repository: any HouseholdRepository
    let store: any HouseholdIdStore
    let clock: @MainActor @Sendable () -> Int64
    let sleep: @MainActor @Sendable (Int64) async throws -> Void
    let newCode: @MainActor (Int64) -> PairingCode
    let retryDelaysMillis: [Int64]
    let onFailure: @MainActor (String, any Error) -> Void

    @ObservationIgnored var extraPairing: ExtraPairingRequest? {
        didSet {
            if oldValue != extraPairing { pairingInputs?.yield(.extraPairingChanged) }
        }
    }

    /// Feeds the pairing loop while it runs (see `observePairing`).
    @ObservationIgnored var pairingInputs: AsyncThrowingStream<PairingInput, any Error>.Continuation?

    public init(
        auth: any KioskAuth,
        repository: any HouseholdRepository,
        store: any HouseholdIdStore,
        clock: @escaping @MainActor @Sendable () -> Int64 = { currentTimeMillis() },
        sleep: @escaping @MainActor @Sendable (Int64) async throws -> Void = { millis in
            try await Task.sleep(for: .milliseconds(max(0, millis)))
        },
        newCode: @escaping @MainActor (Int64) -> PairingCode = { PairingCode.random(nowMillis: $0) },
        retryDelaysMillis: [Int64] = defaultHouseholdRetryDelaysMillis,
        onFailure: @escaping @MainActor (String, any Error) -> Void = { _, _ in }
    ) {
        precondition(!retryDelaysMillis.isEmpty, "At least one retry delay is required.")
        self.auth = auth
        self.repository = repository
        self.store = store
        self.clock = clock
        self.sleep = sleep
        self.newCode = newCode
        self.retryDelaysMillis = retryDelaysMillis
        self.onFailure = onFailure
    }

    /// The household id once known (at once if it already is), then every change: for work
    /// that runs per household (the photo listener, the late wake-up notice).
    public func householdIds() -> AsyncStream<String> {
        let (stream, continuation) = AsyncStream.makeStream(of: String.self, bufferingPolicy: .bufferingNewest(1))
        nextListenerId += 1
        let id = nextListenerId
        householdIdListeners[id] = continuation
        continuation.onTermination = { [weak self] _ in
            Task { @MainActor in self?.householdIdListeners.removeValue(forKey: id) }
        }
        if let current = state.householdId { continuation.yield(current) }
        return stream
    }

    /// Ignored until the household is ready (there is nothing to pair with yet).
    public func requestExtraPairing() {
        guard state.householdId != nil else { return }
        extraPairing = ExtraPairingRequest(
            baselineCount: state.familyMemberCount,
            untilMillis: clock() + extraPairingTimeoutMillis
        )
    }

    public func dismissExtraPairing() {
        extraPairing = nil
    }

    public func run() async {
        var failures = 0
        while !Task.isCancelled {
            do {
                try await runOnce(onHouseholdReady: { failures = 0 })
            } catch {
                if Task.isCancelled { return }
                onFailure("Household sync failed", error)
                state = state.withError(describeError(error))
                let delay = retryDelaysMillis[min(failures, retryDelaysMillis.count - 1)]
                do { try await sleep(delay) } catch { return }
                failures += 1
            }
        }
    }

    private func runOnce(onHouseholdReady: () -> Void) async throws {
        let uid = try await auth.currentOrAnonymousUid()
        let householdId = try await findOrCreateHousehold(uid: uid)
        state = state.withHousehold(householdId)
        onHouseholdReady()
        try await observePairing(householdId: householdId, uid: uid)
    }

    private func findOrCreateHousehold(uid: String) async throws -> String {
        if let stored = store.load(), stored.kioskUid == uid { return stored.householdId }
        let householdId = try await repository.createHousehold(kioskUid: uid)
        store.save(StoredHousehold(kioskUid: uid, householdId: householdId))
        return householdId
    }
}
