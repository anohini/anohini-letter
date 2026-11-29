import FamilyCore
import Foundation
import Observation

/// Startup -> pairing -> Home (owner, 2026-11-29: every home at a glance): one card per home,
/// a tap opens its detail, "..." its settings, "Send" the sending screen, "+" pairing (then
/// the character screen). Holds the homes on this phone, one live `HomeFeed` per home, each
/// home's phone number (kept on this phone only) and what is open over Home; every change
/// replaces an immutable value.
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
    /// What is open over Home.
    private(set) var screens = Screens()
    /// Each home's number for "Call", by household ID (on this phone only).
    private(set) var phoneNumbers: [String: String] = [:]
    private(set) var pairingForm = PairingForm()
    /// The few words and the name typed for the next photo.
    private(set) var photoNote = PhotoNoteDraft()
    /// A short line on Home after a send ("Sent to Mom."), for a few seconds.
    private(set) var toast: String?

    /// Nil in the debug demo: no Firebase at all.
    @ObservationIgnored let services: FamilyServices?
    @ObservationIgnored let hooks: FamilyHooks
    @ObservationIgnored let phones: any PhoneNumberStore
    @ObservationIgnored private(set) var uid: String?
    @ObservationIgnored private var toastTask: Task<Void, Never>?
    /// Debug demo only: the sending screen opens with this form (a photo already chosen).
    @ObservationIgnored var demoSendForm: SendForm?

    init(services: FamilyServices?, hooks: FamilyHooks, phones: any PhoneNumberStore) {
        self.services = services
        self.hooks = hooks
        self.phones = phones
    }

    static func live() -> FamilyModel {
        let services = FamilyServices.live()
        return FamilyModel(
            services: services, hooks: .live(services: services),
            phones: KeyValuePhoneNumberStore(storage: KeychainStorage.phones)
        )
    }

    /// The pairing screen: before the first home, and while adding one.
    var showsPairing: Bool {
        phase == .ready && (homes.isEmpty || screens.isAddingHome)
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

    func pictures(for home: Home) -> (any PictureSource)? {
        context(for: home).flatMap(hooks.extras.pictures(for:))
    }

    func digest(for home: Home) -> (any DigestSource)? {
        context(for: home).flatMap(hooks.extras.digest(for:))
    }

    /// One card per home, a home with a notice first.
    func cards(nowMillis: Int64, timeZone: TimeZone) -> [HomeCard] {
        let pictured = Dictionary(uniqueKeysWithValues: homes.homes.map { home in
            (home.householdId, pictures(for: home)?.state.picturedDays ?? [])
        })
        return homeCards(homes: homes, states: feeds.mapValues(\.state), picturedDays: pictured, nowMillis: nowMillis, timeZone: timeZone)
    }

    /// A blank label keeps the old one.
    func renameHome(_ householdId: String, to label: String) {
        setHomes(homes.renaming(householdId, to: label))
    }

    /// Forgets the home on this phone, with its number (its membership stays in Firestore;
    /// pairing again needs a new code). The last home gone: pairing.
    func removeHome(_ householdId: String) {
        screens = screens.forgetting(householdId)
        phones.save(householdId: householdId, number: nil)
        setHomes(homes.removing(householdId))
    }

    /// The homes change: saved, feeds started for new ones and stopped for removed ones, the
    /// numbers read, the extras told.
    func setHomes(_ list: HomeList, save: Bool = true) {
        homes = list
        if save, let services, let uid, !services.store.save(uid: uid, homes: list) {
            FamilyLog.household.warning("Could not keep the homes on this phone")
        }
        syncFeeds()
        phoneNumbers = Dictionary(uniqueKeysWithValues: list.homes.compactMap { home in
            phones.load(householdId: home.householdId).map { (home.householdId, $0) }
        })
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

    // MARK: What is open over Home

    func openDetail(_ householdId: String) {
        screens = screens.openingDetail(householdId)
    }

    func closeDetail() {
        screens = screens.openingDetail(nil).openingPhotos(nil)
    }

    /// Every photo sent to the home (from the "12 >" beside the photo on her frame now).
    func openPhotos(_ householdId: String) {
        screens = screens.openingPhotos(householdId)
    }

    func closePhotos() {
        screens = screens.openingPhotos(nil)
    }

    func openSettings(_ householdId: String, focusPhone: Bool = false) {
        screens = screens.openingSettings(SettingsRequest(householdId: householdId, focusPhone: focusPhone))
    }

    func closeSettings() {
        screens = screens.openingSettings(nil)
    }

    /// Send; from a home's photos with that home chosen already.
    func openSend(choosing householdId: String? = nil) {
        screens = screens.sending(true, choosing: householdId)
    }

    /// Back to Home; after a send, its short confirmation shows there a while.
    func closeSend(confirmation: String? = nil) {
        screens = screens.sending(false)
        if let confirmation { showToast(confirmation) }
    }

    func openCharacter(_ householdId: String) {
        screens = screens.openingCharacter(householdId)
    }

    func closeCharacter() {
        screens = screens.openingCharacter(nil)
    }

    private func showToast(_ text: String) {
        toastTask?.cancel()
        toast = text
        toastTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 3_500_000_000)
            guard !Task.isCancelled else { return }
            self?.toast = nil
        }
    }

    // MARK: Call

    /// The number typed in a home's settings, kept on this phone at once.
    func phoneChanged(_ householdId: String, _ raw: String) {
        let number = phoneNumberInput(raw)
        phones.save(householdId: householdId, number: number)
        phoneNumbers = phoneNumbers.merging([householdId: number]) { _, new in new }.filter { !$0.value.isEmpty }
    }

    /// "Call Mom": the phone's call prompt with her number, or her settings at the number field.
    func call(_ householdId: String) {
        switch callAction(storedNumber: phoneNumbers[householdId]) {
        case let .dial(link):
            Dialer.open(link)
        case .askForNumber:
            openSettings(householdId, focusPhone: true)
        }
    }

    // MARK: Debug demo

    /// The debug demo: fixed homes and feeds, no Firebase.
    func showDemo(homes list: HomeList, feeds demoFeeds: [String: HomeFeed], screens open: Screens, pairingForm form: PairingForm) {
        homes = list
        pairingForm = form
        feeds = demoFeeds
        phoneNumbers = Dictionary(uniqueKeysWithValues: list.homes.compactMap { home in
            phones.load(householdId: home.householdId).map { (home.householdId, $0) }
        })
        hooks.lifecycle.homesChanged(list.homes.compactMap(context(for:)))
        photoNote = PhotoNoteDraft(name: "Haruto")
        screens = open
        phase = .ready
    }

    func showDemoWords(_ words: String) {
        photoNote = photoNote.withMessage(words)
    }
}

// MARK: Pairing

extension FamilyModel {
    /// "+": the pairing screen over Home, with a way back.
    func beginAddingHome() {
        pairingForm = PairingForm()
        screens = screens.addingHome(true)
    }

    func cancelAddingHome() {
        guard !pairingForm.isWorking else { return }
        screens = screens.addingHome(false)
        pairingForm = PairingForm()
    }

    func codeChanged(_ raw: String) {
        pairingForm = pairingForm.withCode(raw)
    }

    func labelChanged(_ raw: String) {
        pairingForm = pairingForm.withLabel(raw)
    }

    /// The home's number typed with its name (optional; kept on this phone once paired).
    func pairingPhoneChanged(_ raw: String) {
        pairingForm = pairingForm.withPhone(raw)
    }

    /// Paired: the new home joins Home with the number typed for it (on this phone only) and
    /// its character screen opens (Later skips it).
    func pair() {
        guard let services, pairingForm.canSubmit else { return }
        let form = pairingForm
        pairingForm = form.submitting()
        Task {
            switch await services.pairingFlow.pair(rawCode: form.codeInput) {
            case let .paired(householdId):
                if uid == nil { uid = try? await services.auth.currentOrAnonymousUid() }
                keepPairedNumber(form, householdId: householdId, store: phones)
                let list = homes.adding(householdId: householdId, label: form.labelInput)
                setHomes(list)
                // Next, her picture character (when the app offers pictures).
                let offersPictures = list.home(householdId).flatMap(pictures(for:)) != nil
                screens = screens.addingHome(false).openingCharacter(offersPictures ? householdId : nil)
                pairingForm = PairingForm()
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

    /// Takes the chosen photos off a home's frame in batched writes (the debug demo only drops
    /// them from its feed in memory).
    func removePhotos(householdId: String, photoIds: [String]) async -> PhotoRemoveResult {
        guard let services else {
            try? await Task.sleep(nanoseconds: 800_000_000)
            feeds[householdId]?.dropDemoPhotos(Set(photoIds))
            return PhotoRemoveResult(removed: photoIds)
        }
        let result = await services.photoRemover.remove(photoIds, from: householdId)
        FamilyLog.photos.info("Photos taken off: \(result.removed.count) removed, \(result.pending.count) pending, \(result.failed.count) failed")
        return result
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
