import Foundation

/// Runs `operation` and returns its result, or nil once `seconds` have passed first (Kotlin's
/// `withTimeoutOrNull`). Unlike a task group, this returns on time even when the operation
/// ignores cancellation (a Firestore write waiting offline): the operation is cancelled and
/// left to finish on its own; its late result is dropped. Errors of the operation are thrown.
public func withTimeoutOrNil<T: Sendable>(
    seconds: Double,
    operation: @escaping @Sendable () async throws -> T
) async throws -> T? {
    let gate = ResumeGate()
    return try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<T?, any Error>) in
        let work = Task {
            do {
                let value = try await operation()
                if gate.claim() { continuation.resume(returning: value) }
            } catch {
                if gate.claim() { continuation.resume(throwing: error) }
            }
        }
        Task {
            try? await Task.sleep(nanoseconds: UInt64(max(seconds, 0) * 1_000_000_000))
            if gate.claim() {
                work.cancel()
                continuation.resume(returning: nil)
            }
        }
    }
}

/// Lets exactly one of two racing tasks resume a continuation.
private final class ResumeGate: @unchecked Sendable {
    private let lock = NSLock()
    private var claimed = false

    /// True for the first caller only.
    func claim() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        guard !claimed else { return false }
        claimed = true
        return true
    }
}
