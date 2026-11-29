import os

/// Small least-recently-used cache (port of Android's `BoundedCache`). The entry list is
/// replaced, never mutated in place, so readers always see a consistent snapshot. Thread-safe.
public final class BoundedCache<Value: Sendable>: Sendable {
    private struct Entry: Sendable {
        let key: String
        let value: Value
    }

    private let maxEntries: Int
    /// Recency order: the last entry is the most recently used.
    private let entries = OSAllocatedUnfairLock(initialState: [Entry]())

    public init(maxEntries: Int) {
        self.maxEntries = max(0, maxEntries)
    }

    public func get(_ key: String) -> Value? {
        entries.withLock { list in
            guard let entry = list.first(where: { $0.key == key }) else { return nil }
            list = list.filter { $0.key != key } + [entry]
            return entry.value
        }
    }

    public func put(_ key: String, _ value: Value) {
        let limit = maxEntries
        entries.withLock { list in
            list = Array((list.filter { $0.key != key } + [Entry(key: key, value: value)]).suffix(limit))
        }
    }

    /// Drops every entry whose key is not in `keys` (e.g. photos that left the list).
    public func retainOnly(_ keys: Set<String>) {
        entries.withLock { list in list = list.filter { keys.contains($0.key) } }
    }

    public func keys() -> Set<String> {
        entries.withLock { Set($0.map(\.key)) }
    }
}
