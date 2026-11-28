import Foundation

public let maxPairingCodeAttempts = 5

public struct PairingCodeUnavailableError: Error, LocalizedError, Equatable {
    public let attempts: Int

    public var errorDescription: String? {
        "No free pairing code after \(attempts) attempts."
    }
}

/// Issues a fresh code, retrying with a new random code when `tryCreate` reports the
/// code is taken (returns false). Any other failure is thrown immediately. Runs on the
/// caller's actor, so the closures may touch its state.
public func issuePairingCode(
    isolation: isolated (any Actor)? = #isolation,
    maxAttempts: Int = maxPairingCodeAttempts,
    nextCode: () -> PairingCode,
    tryCreate: (PairingCode) async throws -> Bool
) async throws -> PairingCode {
    for _ in 0..<maxAttempts {
        try Task.checkCancellation()
        let candidate = nextCode()
        if try await tryCreate(candidate) { return candidate }
    }
    throw PairingCodeUnavailableError(attempts: maxAttempts)
}
