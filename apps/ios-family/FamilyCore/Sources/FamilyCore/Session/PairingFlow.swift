/// A whole pairing attempt gives up after this long (a pending write can hang offline).
public let pairingTimeoutSeconds = 20.0

public enum PairingFailure: Equatable, Sendable {
    case invalidCode
    case network
    case unknown
}

public enum PairingOutcome: Equatable, Sendable {
    case paired(householdId: String)
    case failed(PairingFailure)
}

private struct PairingRejected: Error {}

/// Family side of household pairing (Android `PairingFlow`): look up the 6-digit code and
/// join its household as a family member. The caller remembers the home with its label.
/// Never throws (except cancellation, reported as unknown).
public struct PairingFlow: Sendable {
    private let auth: any FamilyAuth
    private let repository: any PairingRepository
    private let clock: @Sendable () -> Int64
    private let timeoutSeconds: Double

    public init(
        auth: any FamilyAuth,
        repository: any PairingRepository,
        clock: @escaping @Sendable () -> Int64 = currentTimeMillis,
        timeoutSeconds: Double = pairingTimeoutSeconds
    ) {
        self.auth = auth
        self.repository = repository
        self.clock = clock
        self.timeoutSeconds = timeoutSeconds
    }

    public func pair(rawCode: String) async -> PairingOutcome {
        guard let code = normalizePairingCode(rawCode) else { return .failed(.invalidCode) }
        do {
            let joined = try await withTimeoutOrNil(seconds: timeoutSeconds) { [self] in try await join(code) }
            guard let joined else { return .failed(.network) }
            return .paired(householdId: joined)
        } catch is PairingRejected {
            return .failed(.invalidCode)
        } catch {
            return .failed(failure(of: error.remoteFailure.kind))
        }
    }

    /// The joined household ID; throws `PairingRejected` for a code that does not work.
    private func join(_ code: String) async throws -> String {
        let uid = try await auth.currentOrAnonymousUid()
        guard let record = try await repository.findPairingCode(code) else { throw PairingRejected() }
        // The rules check expiry against server time too; this only avoids a useless write.
        guard clock() < record.expiresAtMillis else { throw PairingRejected() }
        do {
            try await repository.joinHousehold(householdId: record.householdId, uid: uid, code: code)
        } catch {
            // Joining again is an update, which the rules deny: already a member is success.
            let denied = error.remoteFailure.kind == .denied
            guard denied, try await repository.membership(householdId: record.householdId, uid: uid) == .member else { throw error }
        }
        return record.householdId
    }

    private func failure(of kind: RemoteErrorKind) -> PairingFailure {
        switch kind {
        case .denied, .notFound: .invalidCode
        case .network: .network
        case .other: .unknown
        }
    }
}
