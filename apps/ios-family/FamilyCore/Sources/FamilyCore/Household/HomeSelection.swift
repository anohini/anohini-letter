/// What the app shows once it has homes (owner, 2026-11-29: several homes together, not a
/// switcher): one home opens on its TODAY directly; two or more open on the overview, and a
/// tap on a home's card opens its TODAY with a way back.
public enum HomesView: Equatable, Sendable {
    case overview
    /// One home's TODAY; `canGoBack` when the overview lies behind it.
    case today(Home, canGoBack: Bool)
}

/// The view for `homes` with `openHomeId` tapped open (nil: none). Nil when there are no
/// homes (pairing). A tapped home that is gone (removed) falls back to the overview.
public func homesView(homes: HomeList, openHomeId: String?) -> HomesView? {
    guard let first = homes.homes.first else { return nil }
    if homes.count == 1 { return .today(first, canGoBack: false) }
    guard let openHomeId, let open = homes.home(openHomeId) else { return .overview }
    return .today(open, canGoBack: true)
}
