/// What the app shows once it has homes, by the tab shown (`HomeTabChoice`): "All" is the
/// overview of every home (owner, 2026-11-29: several homes together); a home's tab is its
/// TODAY. One home always shows its TODAY.
public enum HomesView: Equatable, Sendable {
    case overview
    /// One home's TODAY.
    case today(Home)
}

/// The view for `homes` with `tab` chosen last (nil: none). Nil when there are no homes
/// (pairing). A tab that is gone (a removed home) falls back to the default tab.
public func homesView(homes: HomeList, tab: HomeTab?) -> HomesView? {
    switch HomeTabChoice(last: tab).shown(in: homes) {
    case .all:
        return .overview
    case let .home(householdId):
        return homes.home(householdId).map(HomesView.today)
    case .add, nil:
        return nil
    }
}
