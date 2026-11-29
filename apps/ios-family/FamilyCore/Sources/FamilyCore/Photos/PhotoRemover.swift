/// A Firestore batched write takes at most this many operations.
public let photoBatchLimit = 500

/// `ids` in order, cut into batches of at most `limit` (at least one per batch).
public func photoBatches(_ ids: [String], limit: Int = photoBatchLimit) -> [[String]] {
    let size = max(limit, 1)
    return stride(from: 0, to: ids.count, by: size).map { Array(ids[$0..<min($0 + size, ids.count)]) }
}

/// Which of the photos were taken off a frame: written, left to the offline queue (sent when
/// the connection is back; they are gone from the phone's view already), or refused. Photo
/// IDs in the order they were given.
public struct PhotoRemoveResult: Equatable, Sendable {
    public let removed: [String]
    public let pending: [String]
    public let failed: [String]

    public init(removed: [String] = [], pending: [String] = [], failed: [String] = []) {
        self.removed = removed
        self.pending = pending
        self.failed = failed
    }

    public var total: Int { removed.count + pending.count + failed.count }
}

/// Takes photos off a home's frame in batched writes of at most `photoBatchLimit`, one batch
/// after the other; a refused batch does not stop the others. Never throws.
public struct PhotoRemover: Sendable {
    private let repository: any PhotoRepository
    private let batchLimit: Int
    private let timeoutSeconds: Double

    public init(repository: any PhotoRepository, batchLimit: Int = photoBatchLimit, timeoutSeconds: Double = photoDeleteTimeoutSeconds) {
        self.repository = repository
        self.batchLimit = batchLimit
        self.timeoutSeconds = timeoutSeconds
    }

    /// Deletes `photoIds` (each once) from `householdId`'s photos.
    public func remove(_ photoIds: [String], from householdId: String) async -> PhotoRemoveResult {
        var seen = Set<String>()
        let unique = photoIds.filter { seen.insert($0).inserted }
        var outcomes: [(ids: [String], outcome: BatchOutcome)] = []
        for batch in photoBatches(unique, limit: batchLimit) {
            outcomes.append((batch, await write(batch, householdId: householdId)))
        }
        func ids(_ outcome: BatchOutcome) -> [String] {
            outcomes.filter { $0.outcome == outcome }.flatMap(\.ids)
        }
        return PhotoRemoveResult(removed: ids(.written), pending: ids(.pending), failed: ids(.refused))
    }

    private enum BatchOutcome {
        case written
        case pending
        case refused
    }

    private func write(_ batch: [String], householdId: String) async -> BatchOutcome {
        do {
            let written: Bool? = try await withTimeoutOrNil(seconds: timeoutSeconds) { [repository] in
                try await repository.delete(householdId: householdId, photoIds: batch)
                return true
            }
            return written == nil ? .pending : .written
        } catch {
            return .refused
        }
    }
}

/// One calm line after taking photos off; nil when all were taken off.
public func photoRemoveMessage(_ result: PhotoRemoveResult) -> String? {
    let done = result.removed.count + result.pending.count
    guard !result.failed.isEmpty else {
        guard !result.pending.isEmpty else { return nil }
        return done == 1 ? "It will be taken off when the connection is back." : "They will be taken off when the connection is back."
    }
    guard done > 0 else {
        return result.failed.count == 1 ? "Couldn't take it off. Try again." : "Couldn't take them off. Try again."
    }
    return "\(done) of \(result.total) taken off. Try again for the rest."
}
