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
/// code", "People" (once paired) and "Debug", which turns it to a page with her motions, the
/// settings, the debug actions and the debug line (with Guided Access); in release builds
/// one page with her motions and the settings. A tap outside closes it. Debug builds caption
/// on a tap anywhere not taken by a button. "People" opens the People dialogs over
/// everything (`PeopleLayer`, on `people`), centred in what the keyboard leaves.
///
/// While a photo hangs on the wall (`state.hungPhoto`, with `largePhoto` to decode it), a tap
/// on the wall frame (`WallFrameTapArea`) shows it large over the room
/// (`LargeWallPhotoLayer`, with the family's words), where two fingers or a double tap zoom
/// it; its round close button, VoiceOver's escape or 30 s without a touch (never while a
/// finger is on it) closes it, and so does the photo leaving the wall (owner, 2026-11-29).
/// The frame's tap never captions (debug) nor opens the menu, and neither does a tap on the
/// large photo.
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
    /// Decodes the hung photo whole for the large view; nil: the frame takes no tap.
    var largePhoto: LargePhotoDecoder?
    /// The home's people for the People dialogs; nil (not paired yet): no "People" entry.
    var people: PeopleMenu?
    @ViewBuilder let room: () -> Room

    @State private var menuOpen: Bool
    @State private var menuPage: RoomMenuPage
    @State private var guidedAccess = false
    @State private var photoViewer = LargePhotoViewer()
    @State private var peopleDialog: PeopleDialog?
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    init(
        state: RoomScreenState,
        actions: KioskActions,
        poses: RoomMenuPoses,
        infoMaxBottom: @escaping (CGSize) -> CGFloat,
        fixedDate: Date? = nil,
        openMenuPage: RoomMenuPage? = nil,
        openPhoto: Bool = false,
        background: HomeBackground = .room,
        largePhoto: LargePhotoDecoder? = nil,
        people: PeopleMenu? = nil,
        openPeople: PeopleDialog? = nil,
        @ViewBuilder room: @escaping () -> Room
    ) {
        self.state = state
        self.actions = actions
        self.poses = poses
        self.infoMaxBottom = infoMaxBottom
        self.fixedDate = fixedDate
        self.background = background
        self.largePhoto = largePhoto
        self.people = people
        self.room = room
        // `openPeople` (UI-only launch): a People dialog starts open.
        _peopleDialog = State(initialValue: openPeople)
        _menuOpen = State(initialValue: openMenuPage != nil)
        _menuPage = State(initialValue: openMenuPage ?? .top)
        // `openPhoto` (UI-only launch): the hung photo starts shown large.
        let viewer = LargePhotoViewer()
        _photoViewer = State(initialValue: openPhoto ? viewer.open(hungPhotoId: state.hungPhoto?.id, nowMillis: largePhotoNowMillis()) : viewer)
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
        // The room never moves for the keyboard; the People dialogs above it do.
        .ignoresSafeArea(.keyboard)
        .overlay {
            if let people {
                PeopleLayer(dialog: $peopleDialog, menu: people)
            }
        }
        .environment(\.brand, BrandRoles.forNight(state.night))
        .environment(\.roomFontScale, RoomFont.scale(for: dynamicTypeSize))
        .kioskChrome()
        .onGuidedAccessChange { guidedAccess = $0 }
        // The large view follows the wall: it closes once its photo no longer hangs.
        .onChange(of: state.hungPhoto?.id) { _, hung in photoViewer = photoViewer.following(hungPhotoId: hung) }
        .task(id: photoViewer.closesAtMillis) { await closePhotoWhenDue() }
    }

    private func screenContent(screen: CGSize, insets: EdgeInsets) -> some View {
        ZStack(alignment: .topLeading) {
            room()
                .frame(width: screen.width, height: screen.height)
            if largePhoto != nil, let hung = state.hungPhoto {
                WallFrameTapArea(screen: screen) { openPhoto(hung.id) }
            }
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
            largePhotoLayer(screen: screen, insets: insets)
        }
        .frame(width: screen.width, height: screen.height)
        .contentShape(Rectangle())
        // A tap on the large photo is part of zooming: it never captions.
        .onTapGesture { if !photoViewer.isOpen { actions.onDebugCapture?() } }
    }

    /// The hung photo large over everything while the viewer is open on it; it fades in and out.
    private func largePhotoLayer(screen: CGSize, insets: EdgeInsets) -> some View {
        ZStack {
            if let decode = largePhoto, let hung = state.hungPhoto, hung.id == photoViewer.photoId {
                LargeWallPhotoLayer(
                    photo: hung,
                    screen: screen,
                    insets: insets,
                    decode: decode,
                    onPress: pressPhoto,
                    onRelease: releasePhoto,
                    onClose: closePhoto
                )
                .transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.3), value: photoViewer.photoId)
    }

    private func openPhoto(_ id: String) {
        photoViewer = photoViewer.open(hungPhotoId: id, nowMillis: largePhotoNowMillis())
    }

    /// A finger goes down on the large photo: it does not close by itself while held.
    private var pressPhoto: TapAction {
        let viewer = $photoViewer
        return { viewer.wrappedValue = viewer.wrappedValue.pressed(nowMillis: largePhotoNowMillis()) }
    }

    /// The last finger is lifted: the 30 s start again from now.
    private var releasePhoto: TapAction {
        let viewer = $photoViewer
        return { viewer.wrappedValue = viewer.wrappedValue.released(nowMillis: largePhotoNowMillis()) }
    }

    private var closePhoto: TapAction {
        let viewer = $photoViewer
        return { viewer.wrappedValue = viewer.wrappedValue.closed() }
    }

    /// Closes the large view once 30 s have passed since its last touch (none while a finger
    /// is on it; restarted once the last is lifted).
    private func closePhotoWhenDue() async {
        guard let closesAt = photoViewer.closesAtMillis else { return }
        let wait = max(0, closesAt - largePhotoNowMillis())
        try? await Task.sleep(for: .milliseconds(wait))
        guard !Task.isCancelled else { return }
        photoViewer = photoViewer.at(nowMillis: largePhotoNowMillis())
    }

    private var menuContent: RoomMenuContent {
        let page = $menuPage
        return roomMenuContent(
            page: menuPage,
            actions: actions,
            background: background,
            openPeople: openPeople,
            openPage: { page.wrappedValue = $0 },
            close: closeMenu
        )
    }

    /// "People" opens the panel; nil (no "People" entry) before pairing.
    private var openPeople: TapAction? {
        guard people != nil else { return nil }
        let dialog = $peopleDialog
        return { dialog.wrappedValue = .people }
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
    /// Real time, or (debug, "Clock: 7:05") the clock set to 7:05 and running on.
    @Environment(\.roomClock) private var roomClock

    var body: some View {
        let glyphHeight = roomClockGlyphHeight(screenWidth: screen.width - insets.leading - insets.trailing, screenHeight: screen.height)
        let cardSpace = roomInfoCardSpace(infoMaxBottom: infoMaxBottom, safeTop: insets.top, glyphHeight: glyphHeight, fontScale: scale)
        VStack(alignment: .leading, spacing: roomInfoGap) {
            HStack(spacing: 0) {
                TimelineView(.everyMinute) { context in
                    FeltClockBlock(date: fixedDate ?? roomClock.shown(context.date), glyphHeight: glyphHeight, route: state.route)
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
