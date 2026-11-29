/// The pages of the felt menu in Ano's room.
public enum RoomMenuPage: Sendable {
    case top
    case debug

    /// Where Back goes from this page: back a page, or nil to close the menu.
    public var back: RoomMenuPage? { self == .debug ? .top : nil }
}

public let debugPageLabel = "Debug"
public let backLabel = "Back"

/// What one page of the room menu shows, top to bottom: a `back` row (to the first page),
/// Ano's motions (`showPoses`), the `entries`, and the debug line (`showDebugStatus`).
public struct RoomMenuContent: Sendable {
    public let back: MenuEntry?
    public let showPoses: Bool
    public let entries: [MenuEntry]
    public let showDebugStatus: Bool
}

/// The room menu's `page`. Debug builds open on two items, "Show pairing code" and "Debug";
/// "Debug" turns the panel to a second page with "Back", Ano's motions, "Show family
/// photos", every debug action and the debug line. Release builds (no debug actions) have
/// one page: Ano's motions, "Show pairing code" and "Show family photos".
///
/// Every entry that does something first `close`s the menu; "Debug" and "Back" only turn
/// the page (`openPage`). Over the family's photos (`background` `.photos`) the toggle is
/// "Show Ano's room" instead.
public func roomMenuContent(
    page: RoomMenuPage,
    actions: KioskActions,
    background: HomeBackground = .room,
    openPage: @escaping TapChoice<RoomMenuPage>,
    close: @escaping TapAction
) -> RoomMenuContent {
    let closing = { (entry: MenuEntry) in
        MenuEntry(label: entry.label) {
            close()
            entry.onClick()
        }
    }
    let pairing = closing(pairingEntry(actions))
    let general = [closing(backgroundToggle(background, show: actions.onShowBackground))]
    guard actions.isDebugBuild else {
        return RoomMenuContent(back: nil, showPoses: true, entries: [pairing] + general, showDebugStatus: false)
    }
    switch page {
    case .top:
        return RoomMenuContent(
            back: nil,
            showPoses: false,
            entries: [pairing, MenuEntry(label: debugPageLabel) { openPage(.debug) }],
            showDebugStatus: false
        )
    case .debug:
        return RoomMenuContent(
            back: MenuEntry(label: backLabel) { openPage(.top) },
            showPoses: true,
            entries: general + debugEntries(actions).map(closing),
            showDebugStatus: true
        )
    }
}
