/*
 * The felt tabs at the top of the homes (owner, 2026-11-29: "I want home tabs to switch"):
 * "All" (the overview) with two or more homes, one tab per home in the family's order, then
 * "+" (add a home). One tab shows at a time; the last one chosen is kept on the phone and
 * opens the app next time, while it is still there.
 */

/// One tab in the row.
public enum HomeTab: Hashable, Sendable {
    /// The overview of every home (two or more homes only).
    case all
    /// One home's TODAY, by household ID.
    case home(String)
    /// "+": opens pairing; never shown or kept as a tab.
    case add

    private static let allValue = "all"
    private static let homePrefix = "home:"

    /// How the tab is kept on the phone: "all" or "home:<householdId>"; "+" is never kept.
    public var storageValue: String? {
        switch self {
        case .all: Self.allValue
        case let .home(householdId): Self.homePrefix + householdId
        case .add: nil
        }
    }

    /// A kept tab; nil for anything this app does not know.
    public init?(storageValue: String) {
        if storageValue == Self.allValue {
            self = .all
        } else if storageValue.hasPrefix(Self.homePrefix), storageValue.count > Self.homePrefix.count {
            self = .home(String(storageValue.dropFirst(Self.homePrefix.count)))
        } else {
            return nil
        }
    }
}

/// The row for `homes`: "All" with two or more homes, one tab per home, then "+". Empty
/// without homes (pairing).
public func homeTabs(_ homes: HomeList) -> [HomeTab] {
    guard !homes.isEmpty else { return [] }
    let all: [HomeTab] = homes.count > 1 ? [.all] : []
    return all + homes.homes.map { .home($0.householdId) } + [.add]
}

/// The last tab the family chose and the tab the homes show. Immutable.
public struct HomeTabChoice: Equatable, Sendable {
    /// Kept across launches; nil: the default.
    public let last: HomeTab?

    public init(last: HomeTab? = nil) {
        self.last = last
    }

    /// The last tab while it is still in the row, else "All" with two or more homes, else
    /// the only home. Nil without homes.
    public func shown(in homes: HomeList) -> HomeTab? {
        let tabs = homeTabs(homes)
        if let last, last != .add, tabs.contains(last) { return last }
        return tabs.first
    }

    /// A tapped tab ("All" or a home in the row) is shown and kept; "+" and anything else
    /// change nothing.
    public func selecting(_ tab: HomeTab, in homes: HomeList) -> HomeTabChoice {
        guard tab != .add, homeTabs(homes).contains(tab) else { return self }
        return HomeTabChoice(last: tab)
    }

    /// A home just paired opens on its tab.
    public func paired(_ householdId: String) -> HomeTabChoice {
        HomeTabChoice(last: .home(householdId))
    }

    /// A removed home's tab is forgotten (the default shows); another tab stays.
    public func removed(_ householdId: String) -> HomeTabChoice {
        last == .home(householdId) ? HomeTabChoice() : self
    }
}

/// The last tab chosen, kept on this phone across launches.
public protocol LastTabStore: Sendable {
    func load() -> HomeTab?
    /// Keeps `tab`; nil (or "+") forgets it.
    func save(_ tab: HomeTab?)
}

/// `LastTabStore` over a `StringStorage`, under `lastTab`.
public struct KeyValueLastTabStore: LastTabStore {
    static let key = "lastTab"

    private let storage: any StringStorage

    public init(storage: any StringStorage) {
        self.storage = storage
    }

    public func load() -> HomeTab? {
        storage.string(forKey: Self.key).flatMap(HomeTab.init(storageValue:))
    }

    public func save(_ tab: HomeTab?) {
        if let value = tab?.storageValue {
            storage.set(value, forKey: Self.key)
        } else {
            storage.removeValue(forKey: Self.key)
        }
    }
}
