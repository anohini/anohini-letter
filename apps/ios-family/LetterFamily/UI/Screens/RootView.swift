import FamilyCore
import SwiftUI

/// The one screen the family app shows at a time: starting, a failed start, pairing, or the
/// homes behind their felt tabs ("All", one per home, "+"). Sets the felt face's scale from
/// the user's text size.
struct RootView: View {
    let model: FamilyModel

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        ZStack {
            switch model.phase {
            case .starting:
                StartingScreen()
            case let .startupFailed(message):
                StartupFailedScreen(message: message, onRetry: model.retryStartup)
            case .ready:
                HomesScreen(model: model)
                    .accessibilityHidden(model.showsPairing)
                if model.showsPairing {
                    PairingScreen(model: model, canCancel: !model.homes.isEmpty)
                        .transition(.move(edge: .bottom))
                }
            }
        }
        .animation(.easeInOut(duration: 0.25), value: model.showsPairing)
        .environment(\.letterFontScale, FeltFont.scale(for: dynamicTypeSize))
        .preferredColorScheme(.light)
    }
}

/// The homes behind the felt tab row, always at the top: "All" shows the overview (two or
/// more homes), a home's tab its TODAY (over the overview, which stays where it was left),
/// "+" opens pairing. A long-press on a home's tab (or the felt dots) opens the home's sheet;
/// its Rename and Remove dialogs open over everything.
private struct HomesScreen: View {
    let model: FamilyModel

    @State private var sheetHome: Home?
    @State private var dialog: HomeDialog?
    @State private var renameText = ""
    @Environment(\.letterFontScale) private var fontScale

    var body: some View {
        let view = model.homesView
        ZStack {
            VStack(spacing: 0) {
                HomeTabRow(
                    tabs: model.tabs, shown: model.shownTab, homes: model.homes,
                    onSelect: model.selectTab,
                    onSettings: { sheetHome = $0 }
                )
                ZStack {
                    if model.homes.count > 1 {
                        OverviewScreen(model: model)
                            .accessibilityHidden(view != .overview)
                    }
                    if case let .today(home) = view {
                        TodayScreen(model: model, home: home)
                            .id(home.householdId)
                            .transition(.opacity)
                    }
                }
                .animation(.easeInOut(duration: 0.2), value: view)
            }
            .background(Palette.warmIvory.ignoresSafeArea())
            .accessibilityHidden(dialog != nil)
            HomeDialogs(model: model, dialog: $dialog, renameText: $renameText)
        }
        .animation(.easeInOut(duration: 0.15), value: dialog)
        .sheet(item: $sheetHome) { home in
            HomeSheetView(
                home: home,
                character: model.context(for: home).flatMap(model.hooks.foldCards.characterCard(for:)),
                onRename: {
                    sheetHome = nil
                    renameText = home.label
                    dialog = .rename(home)
                },
                onRemove: {
                    sheetHome = nil
                    dialog = .remove(home)
                },
                onClose: { sheetHome = nil }
            )
            .environment(\.letterFontScale, fontScale)
        }
    }
}
