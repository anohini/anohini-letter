/// One way to produce a result, e.g. the on-device model or a cloud model.
/// Only `onDevice` tiers are subject to the cooldown; cloud tiers are always tried.
public struct GenerationTier<Result: Sendable>: Sendable {
    public let name: String
    public let onDevice: Bool
    public let generate: @Sendable () async throws -> Result

    public init(name: String, onDevice: Bool, generate: @escaping @Sendable () async throws -> Result) {
        self.name = name
        self.onDevice = onDevice
        self.generate = generate
    }
}

public struct NoGenerationTierError: Error {}

/// Tries tiers in order and returns the first success (port of Android's `TieredGeneration`).
///
/// - A failing on-device tier is put on `cooldown` and skipped until it expires.
/// - If every tier would be skipped, all tiers are tried anyway rather than failing with
///   nothing.
/// - Cancellation is rethrown at once and never counts as a tier failure.
/// - If every tried tier fails, the last error is thrown.
public struct TieredGeneration: Sendable {
    private let cooldown: TierCooldown
    private let onTierFailure: @Sendable (String, any Error) -> Void

    public init(cooldown: TierCooldown, onTierFailure: @escaping @Sendable (String, any Error) -> Void = { _, _ in }) {
        self.cooldown = cooldown
        self.onTierFailure = onTierFailure
    }

    public func run<Result: Sendable>(_ tiers: [GenerationTier<Result>]) async throws -> Result {
        guard !tiers.isEmpty else { throw NoGenerationTierError() }
        var lastError: (any Error)?
        for tier in eligible(tiers) {
            try Task.checkCancellation()
            do {
                let result = try await tier.generate()
                if tier.onDevice { cooldown.markSucceeded(tier.name) }
                return result
            } catch {
                if Task.isCancelled || error is CancellationError { throw error }
                if tier.onDevice { cooldown.markFailed(tier.name) }
                onTierFailure(tier.name, error)
                lastError = error
            }
        }
        throw lastError ?? NoGenerationTierError()
    }

    private func eligible<Result>(_ tiers: [GenerationTier<Result>]) -> [GenerationTier<Result>] {
        let available = tiers.filter { !$0.onDevice || !cooldown.isCoolingDown($0.name) }
        return available.isEmpty ? tiers : available
    }
}
