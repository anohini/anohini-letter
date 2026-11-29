import FamilyCore
import Foundation
import Observation

/// The weekly digest's reads and writes: Firestore and Gemini.
struct DigestServices: Sendable {
    let flow: DigestFlow

    static func live(_ services: FamilyServices) -> DigestServices {
        DigestServices(flow: DigestFlow(repository: FirestoreDigestRepository(auth: services.auth), writer: GeminiDigestWriter()))
    }
}

/// The weekly digest for one household, at the foot of its detail: read once when the home
/// appears, written in the cloud on request. Android: `TimelineActions.kt` (digest).
@MainActor
@Observable
final class DigestModel: DigestSource {
    let householdId: String
    private(set) var card: DigestCardState = .loading

    @ObservationIgnored private let flow: DigestFlow
    @ObservationIgnored private var task: Task<Void, Never>?

    init(householdId: String, services: DigestServices) {
        self.householdId = householdId
        self.flow = services.flow
    }

    /// Reads this week's digest, if there is one.
    func load() {
        card = .loading
        let flow = flow
        let householdId = householdId
        task?.cancel()
        task = Task { [weak self] in
            let outcome = await flow.load(householdId: householdId)
            guard !Task.isCancelled else { return }
            self?.card = outcome.loadedCard
        }
    }

    func retry() {
        guard case .loadFailed = card else { return }
        load()
    }

    /// "Sum up this week": this week's caption text goes to the cloud model.
    func write() {
        guard case .canWrite = card else { return }
        card = .writing
        let flow = flow
        let householdId = householdId
        task?.cancel()
        task = Task { [weak self] in
            let outcome = await flow.write(householdId: householdId)
            guard !Task.isCancelled else { return }
            self?.card = outcome.writtenCard
        }
    }

    func stop() {
        task?.cancel()
    }
}
