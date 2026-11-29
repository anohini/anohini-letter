import FamilyCore
import Observation
import SwiftUI

/// Ano's picture of the day, the picture character and the weekly digest, for every home on
/// the phone (the F2 side of `FamilyHooks`). Each home gets its own `PictureModel` and
/// `DigestModel` when it appears and loses them when it is removed; each home's letters are
/// watched so its newest letter's picture is drawn once a character exists.
@MainActor
final class AnoExtras: LetterPictureSlot, FoldCardsSlot, HomesLifecycle {
    private let pictureServices: PictureServices
    private let digestServices: DigestServices
    private var homes: [String: HomeExtras] = [:]

    init(pictureServices: PictureServices, digestServices: DigestServices) {
        self.pictureServices = pictureServices
        self.digestServices = digestServices
    }

    // MARK: HomesLifecycle

    func homesChanged(_ contexts: [HomeContext]) {
        let wanted = Set(contexts.map(\.householdId))
        for (id, extras) in homes where !wanted.contains(id) {
            extras.stop()
        }
        homes = homes.filter { wanted.contains($0.key) }
        for context in contexts {
            if let existing = homes[context.householdId], existing.feed === context.feed { continue }
            homes[context.householdId]?.stop()
            let extras = HomeExtras(context: context, pictureServices: pictureServices, digestServices: digestServices)
            homes[context.householdId] = extras
            extras.start()
        }
    }

    // MARK: LetterPictureSlot

    func letterPicture(for letter: DailyLetter, in home: HomeContext) -> AnyView? {
        guard let picture = homes[home.householdId]?.pictures.picture(for: letter.day) else { return nil }
        return AnyView(LetterPictureFrame(picture: picture))
    }

    func letterThumbnail(for letter: DailyLetter, in home: HomeContext) -> AnyView? {
        guard case .shown(let illustration) = homes[home.householdId]?.pictures.picture(for: letter.day) else { return nil }
        return AnyView(LetterPictureThumbnail(illustration: illustration))
    }

    // MARK: FoldCardsSlot

    func digestCard(for home: HomeContext) -> AnyView? {
        homes[home.householdId].map { AnyView(DigestCard(model: $0.digest)) }
    }

    func characterCard(for home: HomeContext) -> AnyView? {
        homes[home.householdId].map { AnyView(CharacterCard(model: $0.pictures)) }
    }
}

/// One home's pictures and digest, and the watch on its letters.
@MainActor
private final class HomeExtras {
    let feed: HomeFeed
    let pictures: PictureModel
    let digest: DigestModel
    private var watching = false

    init(context: HomeContext, pictureServices: PictureServices, digestServices: DigestServices) {
        feed = context.feed
        pictures = PictureModel(householdId: context.householdId, services: pictureServices)
        digest = DigestModel(householdId: context.householdId, services: digestServices)
    }

    func start() {
        pictures.start()
        digest.load()
        watching = true
        watchLetters()
    }

    func stop() {
        watching = false
        pictures.stop()
        digest.stop()
    }

    /// Hands the feed's letters to the picture model now and after every change (Observation
    /// re-armed each time), until stopped.
    private func watchLetters() {
        guard watching else { return }
        let letters = withObservationTracking {
            feed.state.letters
        } onChange: { [weak self] in
            Task { @MainActor in self?.watchLetters() }
        }
        pictures.lettersChanged(letters)
    }
}
