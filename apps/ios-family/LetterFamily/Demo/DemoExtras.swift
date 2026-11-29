#if DEBUG
    import FamilyCore
    import Observation
    import SwiftUI

    /// Debug builds only: fixed pictures, characters and digests per demo home, without
    /// Firebase. The character steps only pretend (a moment's "drawing", then the demo's
    /// character); nothing is sent or written anywhere.
    @MainActor
    final class DemoExtras: HomeExtrasSlot, HomesLifecycle {
        private let pictures: [String: DemoPictureModel]
        private let digests: [String: DemoDigestModel]

        init(pictures: [String: DemoPictureModel], digests: [String: DemoDigestModel]) {
            self.pictures = pictures
            self.digests = digests
        }

        func pictures(for home: HomeContext) -> (any PictureSource)? {
            pictures[home.householdId]
        }

        func digest(for home: HomeContext) -> (any DigestSource)? {
            digests[home.householdId]
        }

        func homesChanged(_ homes: [HomeContext]) {}
    }

    /// One demo home's pictures: its character (if any) and Ano's pictures by day.
    @MainActor
    @Observable
    final class DemoPictureModel: PictureSource {
        private(set) var state: PictureUiState

        init(character: Data?, illustrations: [Illustration], maker: CharacterMaker = .idle()) {
            state = PictureUiState(
                character: character.map(CharacterImage.init(jpeg:)), characterLoaded: true, maker: maker,
                illustrations: Dictionary(illustrations.map { ($0.day, $0) }, uniquingKeysWith: { _, last in last }),
                illustrationsLoaded: true
            )
        }

        func openMaker() {
            state = state.withMaker(state.maker.opened())
        }

        func changeConsent(_ agreed: Bool) {
            state = state.withMaker(state.maker.agreed(agreed))
        }

        /// Pretends to draw: the demo's character after a moment.
        func pickPhoto(_ photo: PickedPhoto) {
            guard state.maker.canPick else { return }
            state = state.withMaker(state.maker.photoPicked())
            Task {
                try? await Task.sleep(nanoseconds: 1_200_000_000)
                state = state.withMaker(state.maker.drawn(.drawn(sketchJPEG(DemoSketches.momCharacter, pixelWidth: 512))))
            }
        }

        func useCharacter() {
            guard case let .proposed(jpeg, _) = state.maker else { return }
            state = state.withMaker(state.maker.using())
            Task {
                try? await Task.sleep(nanoseconds: 600_000_000)
                state = state.withCharacter(CharacterImage(jpeg: jpeg)).withMaker(state.maker.saved(.saved))
            }
        }

        func cancelMaker() {
            state = state.withMaker(state.maker.cancelled())
        }

        func removeCharacter() {
            state = state.withCharacter(nil).withMaker(.idle())
        }
    }

    /// One demo home's weekly digest, already written.
    @MainActor
    @Observable
    final class DemoDigestModel: DigestSource {
        private(set) var card: DigestCardState

        init(card: DigestCardState) {
            self.card = card
        }

        func write() {}
        func retry() {}
    }
#endif
