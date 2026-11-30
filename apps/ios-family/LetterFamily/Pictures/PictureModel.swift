import FamilyCore
import Foundation
import Observation

/// Ano's illustration: the daily picture, and the home's people with their portraits.
struct PictureServices: Sendable {
    let auth: any FamilyAuth
    let repository: FirestorePictureRepository
    let peopleRepository: FirestorePeopleRepository
    let daily: DailyPictureFlow
    let people: PeopleFlow

    /// Firestore and Gemini.
    static func live(_ services: FamilyServices) -> PictureServices {
        let repository = FirestorePictureRepository(auth: services.auth)
        let peopleRepository = FirestorePeopleRepository(auth: services.auth)
        let painter = GeminiPicturePainter()
        return PictureServices(
            auth: services.auth,
            repository: repository,
            peopleRepository: peopleRepository,
            daily: DailyPictureFlow(repository: repository, painter: painter),
            people: PeopleFlow(repository: peopleRepository, painter: painter, styleReference: bundledPortraitStyleReference)
        )
    }
}

/// Ano's pictures for one household: listens to the people, their portraits and the daily
/// pictures; draws the newest letter's picture when `pictureToDraw` says so (from the
/// portraits of the people its scene names); adds people, draws their portraits (again) and
/// removes them. Every change replaces `state` with a new value. Android: `PictureActions.kt`.
/// One model per household; a new home gets a new model.
@MainActor
@Observable
final class PictureModel: PictureSource {
    let householdId: String
    private(set) var state = PictureUiState()

    @ObservationIgnored private let services: PictureServices
    @ObservationIgnored private let retryDelay: Duration
    @ObservationIgnored private var letters: [DailyLetter] = []
    @ObservationIgnored private var listeners: [Task<Void, Never>] = []
    @ObservationIgnored private var drawTask: Task<Void, Never>?
    @ObservationIgnored private var portraitTasks: [String: Task<Void, Never>] = [:]

    init(householdId: String, services: PictureServices, retryDelay: Duration = .seconds(feedRetryDelaySeconds)) {
        self.householdId = householdId
        self.services = services
        self.retryDelay = retryDelay
    }

    /// Starts the listeners (once) and reads who is who; a broken listener is logged and
    /// re-attached, quietly. The tasks hold the model weakly: once it is gone, they stop.
    func start() {
        guard listeners.isEmpty else { return }
        let services = services
        let householdId = householdId
        let delay = retryDelay
        listeners = [
            Task { [weak self] in
                await listenQuietly("Illustration", retryDelay: delay, { services.repository.illustrations(householdId: householdId) }) { list in
                    guard let self else { return false }
                    self.update { $0.withIllustrations(list) }
                    return true
                }
            },
            Task { [weak self] in
                await listenQuietly("People", retryDelay: delay, { services.peopleRepository.people(householdId: householdId) }) { list in
                    guard let self else { return false }
                    self.update { $0.withPeople { $0.withList(list) } }
                    return true
                }
            },
            Task { [weak self] in
                await listenQuietly("Portrait", retryDelay: delay, { services.peopleRepository.portraits(householdId: householdId) }) { list in
                    guard let self else { return false }
                    self.update { $0.withPeople { $0.withPortraits(list) } }
                    return true
                }
            },
            Task { [weak self] in
                let myUid = try? await services.auth.currentOrAnonymousUid()
                let kioskUid: String?
                do {
                    kioskUid = try await services.peopleRepository.kioskUid(householdId: householdId)
                } catch {
                    FamilyLog.feed.warning("Kiosk uid not read: \(describeError(error))")
                    kioskUid = nil
                }
                self?.update { $0.withPeople { $0.withUids(my: myUid, kiosk: kioskUid) } }
            }
        ]
    }

    /// Stops listening and drawing (the home was removed from this phone).
    func stop() {
        listeners.forEach { $0.cancel() }
        listeners = []
        drawTask?.cancel()
        portraitTasks.values.forEach { $0.cancel() }
        portraitTasks = [:]
    }

    /// The household's letters changed: the newest one may need its picture.
    func lettersChanged(_ letters: [DailyLetter]) {
        self.letters = letters
        drawIfDue()
    }

    func picture(for day: LocalDay) -> LetterPicture? {
        state.pictureFor(day: day)
    }

    // MARK: People

    func addPerson(name: String, face: EncodedPhoto) async -> PersonAddOutcome {
        // Until the list is read, the limit and the names cannot be checked.
        guard state.people.listLoaded else { return .failed(.network) }
        let outcome = await services.people.add(householdId: householdId, rawName: name, face: face, people: state.people.list)
        if case let .added(added) = outcome {
            FamilyLog.feed.info("Person added; drawing the portrait")
            // Added by this phone, before the listener says so.
            let person = Person(id: added.id, name: added.name, face: added.face, addedBy: state.people.myUid ?? added.addedBy)
            update { $0.withPeople { $0.including(person) } }
            drawPortrait(of: person)
        } else {
            FamilyLog.feed.warning("Person not added: \(String(describing: outcome))")
        }
        return outcome
    }

    func drawPortraitAgain(_ personId: String) {
        guard let person = state.people.list.first(where: { $0.id == personId }) else { return }
        drawPortrait(of: person)
    }

    func removePerson(_ personId: String) async -> Bool {
        portraitTasks[personId]?.cancel()
        portraitTasks[personId] = nil
        update { $0.withPeople { $0.drawingCancelled(personId) } }
        let removed = await services.people.remove(householdId: householdId, personId: personId)
        if removed {
            update { $0.withPeople { $0.removing(personId) } }
        } else {
            FamilyLog.feed.warning("Person not removed")
        }
        return removed
    }

    /// One drawing per person at a time; the outcome is dropped once cancelled (removed).
    private func drawPortrait(of person: Person) {
        guard !state.people.drawing.contains(person.id) else { return }
        update { $0.withPeople { $0.drawingStarted(person.id) } }
        let flow = services.people
        let householdId = householdId
        portraitTasks[person.id] = Task { [weak self] in
            let outcome = await flow.drawPortrait(householdId: householdId, person: person)
            guard !Task.isCancelled, let self else { return }
            if case .drawn = outcome {} else {
                FamilyLog.feed.warning("Portrait not drawn: \(String(describing: outcome))")
            }
            self.portraitTasks[person.id] = nil
            self.update { $0.withPeople { $0.drawingFinished(person.id, outcome: outcome) } }
        }
    }

    // MARK: The day's picture

    private func drawIfDue() {
        guard let request = pictureToDraw(letters, state: state) else { return }
        state = state.drawingStarted(day: request.day)
        let flow = services.daily
        let householdId = householdId
        drawTask = Task { [weak self] in
            let outcome = await flow.draw(householdId: householdId, request: request)
            if case .drawn = outcome {} else {
                FamilyLog.feed.warning("Picture of \(request.day) not drawn: \(String(describing: outcome))")
            }
            self?.update { $0.drawingFinished(day: request.day, outcome: outcome) }
        }
    }

    private func update(_ transform: (PictureUiState) -> PictureUiState) {
        state = transform(state)
        drawIfDue()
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
