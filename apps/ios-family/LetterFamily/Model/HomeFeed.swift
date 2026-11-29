import FamilyCore
import Foundation
import Observation

/// One home kept live: its notes, letters and notices from the start (the overview needs
/// them), and the photos sent to its frame once a screen asks for them. A broken listener
/// is re-attached after `feedRetryDelaySeconds`; only the note listener shows its error
/// (Android `FamilyViewModel.observeWithRetry`). Every update replaces the immutable state.
@MainActor
@Observable
final class HomeFeed {
    let householdId: String
    private(set) var state: HomeFeedState

    @ObservationIgnored private let services: FamilyServices?
    @ObservationIgnored private var tasks: [Task<Void, Never>] = []
    @ObservationIgnored private var photosTask: Task<Void, Never>?

    /// `services` nil: a fixed `initial` state (the debug demo), no listener.
    init(householdId: String, services: FamilyServices?, initial: HomeFeedState = HomeFeedState()) {
        self.householdId = householdId
        self.services = services
        self.state = initial
    }

    func start() {
        guard let services, tasks.isEmpty else { return }
        let id = householdId
        tasks = [
            observe("Caption", { services.captions.captions(householdId: id) },
                    onValue: { feed, captions in feed.state = feed.state.withCaptions(captions) },
                    onError: { feed, kind in feed.state = feed.state.withCaptionError(kind) }),
            observe("Letter", { services.letters.letters(householdId: id) },
                    onValue: { feed, letters in feed.state = feed.state.withLetters(letters) },
                    onError: { feed, _ in feed.state = feed.state.lettersUnavailable() }),
            observe("Notice", { services.notices.notices(householdId: id) },
                    onValue: { feed, notices in feed.state = feed.state.withNotices(notices) })
        ]
    }

    /// Every photo sent to this home's frame (the frame on its detail, the photos screen).
    func startPhotos() {
        guard let services, photosTask == nil else { return }
        let id = householdId
        photosTask = observe("Photo", { services.photos.photos(householdId: id) },
                             onValue: { feed, photos in feed.state = feed.state.withPhotos(photos) })
    }

    /// The debug demo only (no listener): photos taken off disappear, in memory.
    func dropDemoPhotos(_ photoIds: Set<String>) {
        guard services == nil else { return }
        state = state.withPhotos(state.photos.filter { !photoIds.contains($0.id) })
    }

    func stop() {
        tasks.forEach { $0.cancel() }
        tasks = []
        photosTask?.cancel()
        photosTask = nil
    }

    /// Listens until cancelled; a failed listener is reported and re-attached.
    private func observe<T: Sendable>(
        _ name: String,
        _ source: @escaping @MainActor () -> AsyncThrowingStream<T, any Error>,
        onValue: @escaping @MainActor (HomeFeed, T) -> Void,
        onError: @escaping @MainActor (HomeFeed, RemoteErrorKind) -> Void = { _, _ in }
    ) -> Task<Void, Never> {
        let label = "\(name) listener (\(householdId.prefix(6))...)"
        return Task { [weak self] in
            while !Task.isCancelled {
                do {
                    for try await value in source() {
                        guard let self else { return }
                        onValue(self, value)
                    }
                    return
                } catch {
                    guard !Task.isCancelled, let self else { return }
                    let failure = error.remoteFailure
                    FamilyLog.feed.warning("\(label) failed: \(failure)")
                    onError(self, failure.kind)
                }
                try? await Task.sleep(nanoseconds: UInt64(feedRetryDelaySeconds * 1_000_000_000))
            }
        }
    }
}
