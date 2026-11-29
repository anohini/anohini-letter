import KioskCore
import SwiftUI

/// Ano's room (portrait only; Android's `KioskRoomScreen`): the `room` (her video, from the
/// room module) filling the screen, and everything else on the wall above the wall frame,
/// never lower than `infoMaxBottom(screen size)` (from the screen's top: 8 pt above the
/// frame's top, whether a photo hangs or not): the embroidered clock and date at the
/// top-left, the felt menu button at the top-right (flush with the clock), beside the date
/// the route patch of the last note, and under the clock the pairing code when needed, or
/// else the family's few words while their photo hangs. Ano's notes never appear here.
///
/// The menu button opens the felt panel (`roomMenuContent`): in debug builds "Show pairing
/// code" and "Debug", which turns it to a page with her motions, the settings, the debug
/// actions and the debug line (with Guided Access); in release builds one page with her
/// motions and the settings. A tap outside closes it. Debug builds caption on a tap
/// anywhere not taken by a button.
struct KioskRoomScreen<Room: View>: View {
    let state: RoomScreenState
    let actions: KioskActions
    let poses: RoomMenuPoses
    /// The lowest the clock and its card may reach on a screen this size, from its top.
    let infoMaxBottom: (CGSize) -> CGFloat
    /// A fixed time for previews and the UI-only launch; nil follows the clock.
    var fixedDate: Date?
    /// What `room` shows: Ano's room, or the family's photos (the menu's toggle follows it).
    var background: HomeBackground = .room
    @ViewBuilder let room: () -> Room

    @State private var menuOpen: Bool
    @State private var menuPage: RoomMenuPage
    @State private var guidedAccess = false
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    init(
        state: RoomScreenState,
        actions: KioskActions,
        poses: RoomMenuPoses,
        infoMaxBottom: @escaping (CGSize) -> CGFloat,
        fixedDate: Date? = nil,
        openMenuPage: RoomMenuPage? = nil,
        background: HomeBackground = .room,
        @ViewBuilder room: @escaping () -> Room
    ) {
        self.state = state
        self.actions = actions
        self.poses = poses
        self.infoMaxBottom = infoMaxBottom
        self.fixedDate = fixedDate
        self.background = background
        self.room = room
        _menuOpen = State(initialValue: openMenuPage != nil)
        _menuPage = State(initialValue: openMenuPage ?? .top)
    }

    var body: some View {
        // The insets come from a reader inside the safe area (one that ignores it sees none);
        // the screen is laid out edge to edge by the inner one.
        GeometryReader { safeArea in
            let insets = safeArea.safeAreaInsets
            GeometryReader { geometry in
                screenContent(screen: geometry.size, insets: insets)
            }
            .ignoresSafeArea()
        }
        .environment(\.brand, BrandRoles.forNight(state.night))
        .environment(\.roomFontScale, RoomFont.scale(for: dynamicTypeSize))
        .kioskChrome()
        .onGuidedAccessChange { guidedAccess = $0 }
    }

    private func screenContent(screen: CGSize, insets: EdgeInsets) -> some View {
        ZStack(alignment: .topLeading) {
            room()
                .frame(width: screen.width, height: screen.height)
            RoomInfo(
                state: state,
                fixedDate: fixedDate,
                screen: screen,
                insets: insets,
                infoMaxBottom: infoMaxBottom(screen),
                onPairingDone: actions.onPairingDone
            )
            FeltMenuButton {
                menuPage = .top
                menuOpen = true
            }
            .padding(.top, insets.top + roomOuterPadding)
            .padding(.trailing, insets.trailing + roomOuterPadding)
            .frame(width: screen.width, height: screen.height, alignment: .topTrailing)
            RoomMenuLayer(
                isOpen: menuOpen,
                content: menuContent,
                poses: poses,
                debugStatus: state.debugStatus.map { debugLine($0, guidedAccess: guidedAccess) },
                screen: screen,
                safeTop: insets.top,
                onDismiss: closeMenu
            )
        }
        .frame(width: screen.width, height: screen.height)
        .contentShape(Rectangle())
        .onTapGesture { actions.onDebugCapture?() }
    }

    private var menuContent: RoomMenuContent {
        let page = $menuPage
        return roomMenuContent(page: menuPage, actions: actions, background: background, openPage: { page.wrappedValue = $0 }, close: closeMenu)
    }

    private var closeMenu: TapAction {
        let open = $menuOpen
        return { open.wrappedValue = false }
    }
}

/// The clock row (beside the menu button) and the one card under it, in what is left above
/// the wall frame: each card fits itself to that space.
private struct RoomInfo: View {
    let state: RoomScreenState
    let fixedDate: Date?
    let screen: CGSize
    let insets: EdgeInsets
    let infoMaxBottom: CGFloat
    let onPairingDone: TapAction

    @Environment(\.roomFontScale) private var scale

    var body: some View {
        let glyphHeight = roomClockGlyphHeight(screenWidth: screen.width - insets.leading - insets.trailing, screenHeight: screen.height)
        let cardSpace = roomInfoCardSpace(infoMaxBottom: infoMaxBottom, safeTop: insets.top, glyphHeight: glyphHeight, fontScale: scale)
        VStack(alignment: .leading, spacing: roomInfoGap) {
            HStack(spacing: 0) {
                TimelineView(.everyMinute) { context in
                    FeltClockBlock(date: fixedDate ?? context.date, glyphHeight: glyphHeight, route: state.route)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Color.clear.frame(width: feltMenuButtonSize + clockButtonGap, height: 0)
            }
            RoomInfoCardView(card: state.infoCard, maxHeight: cardSpace, onPairingDone: onPairingDone)
        }
        // Below the status bar and the sensor housing; the wall behind stays edge to edge.
        // No padding at the bottom: the limit already keeps its margin above the frame.
        .padding(.top, insets.top + roomOuterPadding)
        .padding(.leading, insets.leading + roomOuterPadding)
        .padding(.trailing, insets.trailing + roomOuterPadding)
        .frame(width: screen.width, alignment: .topLeading)
        .frame(maxHeight: max(infoMaxBottom, 0), alignment: .top)
    }
}

/// The card under the clock (`RoomScreenState.infoCard`), at a readable width; a card that
/// comes or goes fades, and nothing above it moves.
private struct RoomInfoCardView: View {
    let card: RoomInfoCard?
    let maxHeight: CGFloat
    let onPairingDone: TapAction

    var body: some View {
        ZStack(alignment: .topLeading) {
            switch card {
            case .pairing(let code, let withDone):
                RoomPairingCard(code: code, maxHeight: maxHeight, onDone: withDone ? onPairingDone : nil)
                    .transition(.opacity)
            case .words(let message):
                RoomWordsCard(message: message, maxHeight: maxHeight)
                    .transition(.opacity)
            case nil:
                EmptyView()
            }
        }
        .frame(maxWidth: roomCardMaxWidth, alignment: .leading)
        .animation(.easeInOut(duration: 0.3), value: card)
    }
}
