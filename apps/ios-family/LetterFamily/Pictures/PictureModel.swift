import FamilyCore
import Foundation
import Observation

/// Ano's illustration: the character's store and maker, and the daily picture.
struct PictureServices: Sendable {
    let repository: FirestorePictureRepository
    let character: CharacterFlow
    let daily: DailyPictureFlow

    /// Firestore, the app's photo encoder (resized, no EXIF or location) and Gemini.
    static func live(_ services: FamilyServices) -> PictureServices {
        let repository = FirestorePictureRepository(auth: services.auth)
        let painter = GeminiPicturePainter()
        return PictureServices(
            repository: repository,
            character: CharacterFlow(encoder: services.encoder, painter: painter, repository: repository),
            daily: DailyPictureFlow(repository: repository, painter: painter)
        )
    }
}

/// Ano's pictures for one household: listens to the character and the daily pictures, draws
/// the newest letter's picture when `pictureToDraw` says so, and runs the character maker
/// (the character screen). Every change replaces `state` with a new value.
/// Android: `PictureActions.kt`. One model per household; a new home gets a new model.
@MainActor
@Observable
final class PictureModel: PictureSource {
    let householdId: String
    private(set) var state = PictureUiState()

    @ObservationIgnored private let services: PictureServices
    @ObservationIgnored private let retryDelay: Duration
    @ObservationIgnored private var letters: [DailyLetter] = []
    @ObservationIgnored private var listeners: [Task<Void, Never>] = []
    @ObservationIgnored private var makerTask: Task<Void, Never>?
    @ObservationIgnored private var drawTask: Task<Void, Never>?

    init(householdId: String, services: PictureServices, retryDelay: Duration = .seconds(feedRetryDelaySeconds)) {
        self.householdId = householdId
        self.services = services
        self.retryDelay = retryDelay
    }

    /// Starts the two listeners (once); a broken listener is logged and re-attached, quietly.
    /// The tasks hold the model weakly: once it is gone, they stop listening.
    func start() {
        guard listeners.isEmpty else { return }
        let repository = services.repository
        let householdId = householdId
        let delay = retryDelay
        listeners = [
            Task { [weak self] in
                await listenQuietly("Character", retryDelay: delay, { repository.character(householdId: householdId) }) { character in
                    guard let self else { return false }
                    self.update { $0.withCharacter(character) }
                    return true
                }
            },
            Task { [weak self] in
                await listenQuietly("Illustration", retryDelay: delay, { repository.illustrations(householdId: householdId) }) { list in
                    guard let self else { return false }
                    self.update { $0.withIllustrations(list) }
                    return true
                }
            }
        ]
    }

    /// Stops listening and drawing (the home was switched away from, or the screen closed).
    func stop() {
        listeners.forEach { $0.cancel() }
        listeners = []
        makerTask?.cancel()
        drawTask?.cancel()
    }

    /// The household's letters changed: the newest one may need its picture.
    func lettersChanged(_ letters: [DailyLetter]) {
        self.letters = letters
        drawIfDue()
    }

    func picture(for day: LocalDay) -> LetterPicture? {
        state.pictureFor(day: day)
    }

    func openMaker() {
        updateMaker { $0.opened() }
    }

    func changeConsent(_ agreed: Bool) {
        updateMaker { $0.agreed(agreed) }
    }

    /// The one photo from the system picker: sent once to draw the character, then dropped.
    func pickPhoto(_ photo: PickedPhoto) {
        guard state.maker.canPick else { return }
        updateMaker { $0.photoPicked() }
        makerTask?.cancel()
        let flow = services.character
        makerTask = Task { [weak self] in
            let outcome = await flow.draw(photo: photo)
            guard !Task.isCancelled else { return }
            self?.updateMaker { $0.drawn(outcome) }
        }
    }

    /// "Use": only the confirmed character is stored, with consent.
    func useCharacter() {
        guard case .proposed(let jpeg, _) = state.maker else { return }
        updateMaker { $0.using() }
        makerTask?.cancel()
        let flow = services.character
        let householdId = householdId
        makerTask = Task { [weak self] in
            let outcome = await flow.save(householdId: householdId, jpeg: jpeg)
            guard !Task.isCancelled else { return }
            self?.updateMaker { $0.saved(outcome) }
        }
    }

    func cancelMaker() {
        makerTask?.cancel()
        updateMaker { $0.cancelled() }
    }

    /// Pictures already drawn stay (the rules keep them).
    func removeCharacter() {
        let flow = services.character
        let householdId = householdId
        Task { [weak self] in
            let removed = await flow.remove(householdId: householdId)
            self?.updateMaker { _ in .idle(message: removed ? nil : characterRemoveFailedText) }
        }
    }

    private func drawIfDue() {
        guard let request = pictureToDraw(letters, state: state), let character = state.character else { return }
        state = state.drawingStarted(day: request.day)
        let flow = services.daily
        let householdId = householdId
        drawTask = Task { [weak self] in
            let outcome = await flow.draw(householdId: householdId, request: request, character: character)
            if case .drawn = outcome {} else {
                FamilyLog.feed.warning("Picture of \(request.day) not drawn: \(outcome)")
            }
            self?.update { $0.drawingFinished(day: request.day, outcome: outcome) }
        }
    }

    private func update(_ transform: (PictureUiState) -> PictureUiState) {
        state = transform(state)
        drawIfDue()
    }

    private func updateMaker(_ transform: (CharacterMaker) -> CharacterMaker) {
        state = state.withMaker(transform(state.maker))
    }
}

/// Listens until cancelled or until `onValue` says the listener is no longer wanted; a broken
/// listener is logged and re-attached after `retryDelay` (Android `PictureActions.listen`).
@MainActor
private func listenQuietly<T: Sendable>(
    _ name: String,
    retryDelay: Duration,
    _ source: @escaping @Sendable () -> AsyncThrowingStream<T, any Error>,
    onValue: @MainActor (T) -> Bool
) async {
    while !Task.isCancelled {
        do {
            for try await value in source() {
                guard onValue(value) else { return }
            }
            return
        } catch {
            FamilyLog.feed.warning("\(name) listener failed: \(describeError(error))")
            try? await Task.sleep(for: retryDelay)
        }
    }
}
