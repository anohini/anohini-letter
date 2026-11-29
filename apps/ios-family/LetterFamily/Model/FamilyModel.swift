import FamilyCore
import Foundation
import Observation

/// Startup -> pairing -> the homes: one home's TODAY, or with two or more the overview
/// (Android `FamilyViewModel`, for several homes). Holds the homes on this phone and one
/// live `HomeFeed` each; every change replaces an immutable value.
@MainActor
@Observable
final class FamilyModel {
    enum Phase: Equatable {
        /// Signing in and checking the stored homes.
        case starting
        case startupFailed(String)
        case ready
    }

    private(set) var phase: Phase = .starting
    /// The homes on this phone, in the family's order.
    private(set) var homes = HomeList()
    /// One live feed per home.
    private(set) var feeds: [String: HomeFeed] = [:]
    /// The home whose TODAY is open over the overview (two or more homes); nil: the overview.
    var openHomeId: String?
    /// "Add a home" is open over the homes (the first pairing needs no flag: no homes yet).
    private(set) var isAddingHome = false
    private(set) var pairingForm = PairingForm()
    /// The few words and the name typed for the next photos.
    private(set) var photoNote = PhotoNoteDraft()
    private(set) var photoSend = PhotoSendState()

    /// Nil in the debug demo: no Firebase at all.
    @ObservationIgnored let services: FamilyServices?
    @ObservationIgnored let hooks: FamilyHooks
    @ObservationIgnored private(set) var uid: String?

    init(services: FamilyServices?, hooks: FamilyHooks) {
        self.services = services
        self.hooks = hooks
    }

    static func live() -> FamilyModel {
        let services = FamilyServices.live()
        return FamilyModel(services: services, hooks: .live(services: services))
    }

    /// What the homes show; nil when there are none (pairing).
    var homesView: HomesView? {
        FamilyCore.homesView(homes: homes, openHomeId: openHomeId)
    }

    /// The pairing screen: before the first home, and while adding one.
    var showsPairing: Bool {
        phase == .ready && (homes.isEmpty || isAddingHome)
    }

    func start() {
        guard let services else { return }
        phase = .starting
        Task {
            do {
                let result = try await services.startup.resolve()
                uid = result.uid
                photoNote = PhotoNoteDraft().withName(services.senderName.load() ?? "")
                setHomes(result.homes, save: false)
                phase = .ready
            } catch {
                let failure = error.remoteFailure
                FamilyLog.app.error("Startup failed: \(failure)")
                phase = .startupFailed(startupErrorMessage(failure.kind))
            }
        }
    }

    func retryStartup() {
        if case .startupFailed = phase { start() }
    }

    // MARK: Homes

    func feed(for householdId: String) -> HomeFeed? {
        feeds[householdId]
    }

    func context(for home: Home) -> HomeContext? {
        feeds[home.householdId].map { HomeContext(home: home, feed: $0) }
    }

    /// The recent notices of every home, newest first, labelled when there are several homes.
    func notices(nowMillis: Int64) -> [HomeNotice] {
        noticesAcrossHomes(homes: homes, noticesByHome: feeds.mapValues(\.state.notices), nowMillis: nowMillis)
    }

    /// One overview card per home.
    func cards(nowMillis: Int64, timeZone: TimeZone) -> [HomeCard] {
        homeCards(homes: homes, states: feeds.mapValues(\.state), nowMillis: nowMillis, timeZone: timeZone)
    }

    func openHome(_ householdId: String) {
        openHomeId = householdId
    }

    func closeHome() {
        openHomeId = nil
    }

    /// A blank label keeps the old one.
    func renameHome(_ householdId: String, to label: String) {
        setHomes(homes.renaming(householdId, to: label))
    }

    /// Forgets the home on this phone (its membership stays in Firestore; pairing again
    /// needs a new code). The last home gone: pairing.
    func removeHome(_ householdId: String) {
        if openHomeId == householdId { openHomeId = nil }
        setHomes(homes.removing(householdId))
    }

    /// The homes change: saved, feeds started for new ones and stopped for removed ones, F2 told.
    func setHomes(_ list: HomeList, save: Bool = true) {
        homes = list
        if save, let services, let uid, !services.store.save(uid: uid, homes: list) {
            FamilyLog.household.warning("Could not keep the homes on this phone")
        }
        syncFeeds()
        hooks.lifecycle.homesChanged(list.homes.compactMap(context(for:)))
    }

    private func syncFeeds() {
        let wanted = Set(homes.homes.map(\.householdId))
        for (id, feed) in feeds where !wanted.contains(id) {
            feed.stop()
        }
        var next = feeds.filter { wanted.contains($0.key) }
        for home in homes.homes where next[home.householdId] == nil {
            let feed = HomeFeed(householdId: home.householdId, services: services)
            feed.start()
            next[home.householdId] = feed
        }
        feeds = next
    }

    /// The debug demo: fixed homes and feeds, no Firebase.
    func showDemo(homes list: HomeList, feeds demoFeeds: [String: HomeFeed]) {
        homes = list
        feeds = demoFeeds
        photoNote = PhotoNoteDraft(name: "Haruto")
        phase = .ready
    }
}

// MARK: Pairing

extension FamilyModel {
    /// "Add a home": the pairing screen over the homes, with a way back.
    func beginAddingHome() {
        pairingForm = PairingForm()
        isAddingHome = true
    }

    func cancelAddingHome() {
        guard !pairingForm.isWorking else { return }
        isAddingHome = false
        pairingForm = PairingForm()
    }

    func codeChanged(_ raw: String) {
        pairingForm = pairingForm.withCode(raw)
    }

    func labelChanged(_ raw: String) {
        pairingForm = pairingForm.withLabel(raw)
    }

    func pair() {
        guard let services, pairingForm.canSubmit else { return }
        let form = pairingForm
        pairingForm = form.submitting()
        Task {
            switch await services.pairingFlow.pair(rawCode: form.codeInput) {
            case let .paired(householdId):
                if uid == nil { uid = try? await services.auth.currentOrAnonymousUid() }
                setHomes(homes.adding(householdId: householdId, label: form.labelInput))
                isAddingHome = false
                pairingForm = PairingForm()
                // With several homes the new one opens on its TODAY, over the overview.
                openHomeId = homes.count > 1 ? householdId : nil
            case let .failed(reason):
                pairingForm = pairingForm.failed(reason)
            }
        }
    }
}

// MARK: Photos

extension FamilyModel {
    /// The few words for the next photos (one line, at most 80 characters).
    func photoMessageChanged(_ raw: String) {
        photoNote = photoNote.withMessage(raw)
    }

    /// The sender's name for those words (at most 20 characters), remembered on the phone.
    func photoNameChanged(_ raw: String) {
        photoNote = photoNote.withName(raw)
    }

    /// Sends the picked photos with the typed words, if any, to every chosen home. The
    /// message is cleared for the next photos; the name is remembered on the phone.
    func sendPhotos(_ photos: [PickedPhoto], to targets: SendTargets) {
        guard let services, !photos.isEmpty, targets.canSend, !photoSend.isSending else { return }
        let note = photoNote.photoNote
        let householdIds = targets.chosenIds
        services.senderName.save(trimmedOrNil(photoNote.name))
        photoSend = .started(total: min(photos.count, maxPhotosPerSend))
        photoNote = PhotoNoteDraft(name: photoNote.name)
        Task {
            let report = await services.photoSender.send(to: householdIds, photos: photos, note: note) { done, total in
                self.photoSend = self.photoSend.progressed(done: done, total: total)
            }
            FamilyLog.photos.info("Photo send: \(report)")
            photoSend = .finished(photoSendMessage(report, homeCount: householdIds.count))
        }
    }

    /// Takes a photo back from a home frame.
    func deletePhoto(householdId: String, photoId: String) {
        guard let services else { return }
        Task {
            let message: String
            do {
                let removed: Bool? = try await withTimeoutOrNil(seconds: photoDeleteTimeoutSeconds) {
                    try await services.photos.delete(householdId: householdId, photoId: photoId)
                    return true
                }
                message = removed == nil ? photoRemovePendingText : photoRemovedText
            } catch {
                FamilyLog.photos.warning("Photo delete failed: \(describeError(error))")
                message = photoRemoveFailedText
            }
            photoSend = photoSend.withMessage(message)
        }
    }
}
