import FamilyCore
import SwiftUI

/// The one screen the family app shows at a time: starting, a failed start, or Home with
/// what is open over it (a home's detail and its photos, Send, pairing, the character screen; a home's
/// settings as a sheet). Sets the felt face's scale from the user's text size.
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
                ReadyScreens(model: model)
            }
        }
        .environment(\.letterFontScale, FeltFont.scale(for: dynamicTypeSize))
        .preferredColorScheme(.light)
    }
}

/// Home at the bottom; a detail (and a home's photos over it) slides in from the side, Send,
/// pairing and the character screen rise from the bottom. Only the top one is heard by VoiceOver.
private struct ReadyScreens: View {
    let model: FamilyModel

    @Environment(\.letterFontScale) private var fontScale

    var body: some View {
        let screens = model.screens
        let detail = screens.detail.flatMap(model.homes.home)
        let photos = screens.photos.flatMap(model.homes.home)
        let character = screens.character.flatMap(model.homes.home)
        let characterPictures = character.flatMap(model.pictures(for:))
        let covered = model.showsPairing || screens.isSending || characterPictures != nil
        ZStack {
            HomeScreen(model: model)
                .accessibilityHidden(detail != nil || covered)
            if let detail {
                DetailScreen(model: model, home: detail)
                    .id(detail.householdId)
                    .transition(.move(edge: .trailing))
                    .accessibilityHidden(covered || photos != nil)
                    .zIndex(1)
            }
            if let photos {
                PhotosScreen(model: model, home: photos)
                    .id(photos.householdId)
                    .transition(.move(edge: .trailing))
                    .accessibilityHidden(covered)
                    .zIndex(1.5)
            }
            if screens.isSending {
                SendScreen(model: model)
                    .transition(.move(edge: .bottom))
                    .zIndex(2)
            }
            if model.showsPairing {
                PairingScreen(model: model, canCancel: !model.homes.isEmpty)
                    .transition(.move(edge: .bottom))
                    .zIndex(3)
            }
            if let character, let characterPictures {
                CharacterScreen(home: character, pictures: characterPictures, onDone: model.closeCharacter)
                    .id(character.householdId)
                    .transition(.move(edge: .bottom))
                    .zIndex(4)
            }
        }
        .animation(.easeInOut(duration: 0.28), value: screens)
        .animation(.easeInOut(duration: 0.28), value: model.showsPairing)
        .sheet(item: Binding(get: { model.screens.settings }, set: { if $0 == nil { model.closeSettings() } })) { request in
            if let home = model.homes.home(request.householdId) {
                HomeSettingsSheet(model: model, home: home, focusPhone: request.focusPhone)
                    .environment(\.letterFontScale, fontScale)
            }
        }
    }
}
