import FamilyCore
import SwiftUI

/// The one screen the family app shows at a time: starting, a failed start, pairing, or the
/// homes (one home's TODAY, or the overview with a home's TODAY over it). Sets the felt
/// face's scale from the user's text size.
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

/// The homes: one home opens on its TODAY directly; two or more on the overview, with a
/// tapped home's TODAY over it (the overview stays where it was left).
private struct HomesScreen: View {
    let model: FamilyModel

    var body: some View {
        let view = model.homesView
        ZStack {
            if model.homes.count > 1 {
                OverviewScreen(model: model)
                    .accessibilityHidden(view != .overview)
            }
            if case let .today(home, canGoBack) = view {
                TodayScreen(model: model, home: home, canGoBack: canGoBack)
                    .id(home.householdId)
                    .transition(.move(edge: .trailing))
            }
        }
        .animation(.easeInOut(duration: 0.25), value: view)
    }
}
