import FamilyCore
import Foundation
import Observation

/// Startup -> pairing -> the homes, behind felt tabs: "All" (the overview, with two or more
/// homes), one tab per home (its TODAY) and "+" (Android `FamilyViewModel`, for several
/// homes). Holds the homes on this phone, the tab chosen last and one live `HomeFeed` per
/// home; every change replaces an immutable value.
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
    /// The tab chosen last (kept across launches); what it shows is `shownTab`.
    private(set) var tabChoice = HomeTabChoice()
    /// "Add a home" is open over the homes (the first pairing needs no flag: no homes yet).
    private(set) var isAddingHome = false
    private(set) var pairingForm = PairingForm()
    /// The few words and the name typed for the next photo.
    private(set) var photoNote = PhotoNoteDraft()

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
        FamilyCore.homesView(homes: homes, tab: tabChoice.last)
    }

    /// The tab row: "All" with two or more homes, one tab per home, then "+".
    var tabs: [HomeTab] {
        homeTabs(homes)
    }

    /// The tab whose screen shows; nil without homes.
    var shownTab: HomeTab? {
        tabChoice.shown(in: homes)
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
                tabChoice = HomeTabChoice(last: services.lastTab.load())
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

    /// A tab tapped: "All" or a home is shown (and kept for the next launch); "+" adds a home.
    func selectTab(_ tab: HomeTab) {
        if tab == .add {
            beginAddingHome()
        } else {
            remember(tabChoice.selecting(tab, in: homes))
        }
    }

    /// A card on the overview: that home's tab.
    func openHome(_ householdId: String) {
        selectTab(.home(householdId))
    }

    private func remember(_ choice: HomeTabChoice) {
        guard choice != tabChoice else { return }
        tabChoice = choice
        services?.lastTab.save(choice.last)
    }

    /// A blank label keeps the old one.
    func renameHome(_ householdId: String, to label: String) {
        setHomes(homes.renaming(householdId, to: label))
    }

    /// Forgets the home on this phone (its membership stays in Firestore; pairing again
    /// needs a new code). The last home gone: pairing.
    func removeHome(_ householdId: String) {
        remember(tabChoice.removed(householdId))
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
                // The new home opens on its tab.
                remember(tabChoice.paired(householdId))
            case let .failed(reason):
                pairingForm = pairingForm.failed(reason)
            }
        }
    }
}

// MARK: Photos

extension FamilyModel {
    /// The few words for the next photo (one line, at most 80 characters).
    func photoMessageChanged(_ raw: String) {
        photoNote = photoNote.withMessage(raw)
    }

    /// The sender's name for those words (at most 20 characters), remembered on the phone.
    func photoNameChanged(_ raw: String) {
        photoNote = photoNote.withName(raw)
    }

    /// Reads the picked photo and resizes it (1280 px, JPEG, no metadata) right after it is
    /// picked, in memory only; nothing is uploaded until "Send".
    func preparePhoto(_ photo: PickedPhoto) async -> PhotoPreparation {
        await FamilyCore.preparePhoto(photo, encoder: services?.encoder ?? ImageIOPhotoEncoder())
    }

    /// Sends the chosen photo with the typed words, if any, to every chosen home. The name is
    /// remembered on the phone; the words are cleared unless a home was missed (to try again).
    func sendPhoto(_ photo: EncodedPhoto, to targets: SendTargets) async -> PhotoSendResult {
        let householdIds = targets.chosenIds
        guard !householdIds.isEmpty else { return PhotoSendResult() }
        let note = photoNote.photoNote
        let result: PhotoSendResult
        if let services {
            services.senderName.save(trimmedOrNil(photoNote.name))
            result = await services.photoSender.send(photo, to: householdIds, note: note)
            FamilyLog.photos.info("Photo send: \(result.sent.count) sent, \(result.pending.count) pending, \(result.failed.count) failed")
        } else {
            result = await demoSend(to: householdIds)
        }
        if result.failed.isEmpty { photoNote = photoNote.clearingMessage() }
        return result
    }

    /// The debug demo writes nothing: a moment's wait, then "sent".
    private func demoSend(to householdIds: [String]) async -> PhotoSendResult {
        try? await Task.sleep(nanoseconds: 800_000_000)
        return PhotoSendResult(sent: householdIds)
    }

    /// Takes a photo back from a home frame; the sentence to show (nil in the debug demo).
    func deletePhoto(householdId: String, photoId: String) async -> String? {
        guard let services else { return nil }
        do {
            let removed: Bool? = try await withTimeoutOrNil(seconds: photoDeleteTimeoutSeconds) {
                try await services.photos.delete(householdId: householdId, photoId: photoId)
                return true
            }
            return removed == nil ? photoRemovePendingText : photoRemovedText
        } catch {
            FamilyLog.photos.warning("Photo delete failed: \(describeError(error))")
            return photoRemoveFailedText
        }
    }
}
