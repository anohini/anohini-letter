import CoreGraphics
import Foundation
import KioskCore
import Observation

/// Everything the kiosk model runs on; built by `KioskModel.live()` (previews can build
/// their own).
struct KioskDependencies {
    let household: HouseholdSession
    let notes: NotePipeline<CGImage>
    let gate: CaptureGate
    let uploader: any CaptionUploader
    let feed: any FrameFeed
    let tierCooldown: TierCooldown
    let motion: MotionActivity
    let photoSource: FirestorePhotoSource?
    let lateWakeUp: LateWakeUpMonitor?
    /// The Vision change check the note pipeline uses (also for debug calibration).
    let sceneGate: VisionSceneGate
    /// Monotonic milliseconds (motion sampling, the room's light).
    let clock: @Sendable () -> Int64
    let currentUid: @MainActor () -> String?
}

/// The kiosk's pipeline state holder (port of Android's `KioskViewModel`, without Ano's
/// room): camera frames -> motion and the room's light -> capture gate -> note pipeline ->
/// screen, Ano and Firestore; plus the household session, the photo listener and the late
/// wake-up notice once the household is ready. Captioning never depends on the household.
/// The running parts are in `KioskModel+Running.swift`.
@MainActor
@Observable
final class KioskModel: KioskPipeline {
    let household: HouseholdSession
    private(set) var caption = CaptionStatus()
    private(set) var cameraError: String?
    private(set) var photos: [HomePhoto]?
    private(set) var isDark: Bool?
    private(set) var roomLight = RoomLightReading()
    private(set) var showsSampleFamilyMessage = false

    @ObservationIgnored let dependencies: KioskDependencies
    @ObservationIgnored let noteHub = NoteEventHub()
    @ObservationIgnored var analyzer: FrameAnalyzer?
    /// The frame feed runs at most once: wanted while in front; starting or running.
    @ObservationIgnored var framesWanted = false
    @ObservationIgnored var framesStarting = false
    @ObservationIgnored var framesRunning = false
    @ObservationIgnored var householdTask: Task<Void, Never>?
    @ObservationIgnored var perHouseholdTasks: [Task<Void, Never>] = []
    /// Debug: the `-sceneWatch` calibration loop.
    @ObservationIgnored var sceneWatchTask: Task<Void, Never>?
    /// Debug: one caption as soon as the camera runs (launch argument `-captionOnLaunch`).
    @ObservationIgnored var captionOnLaunch = KioskModel.debugArgument("-captionOnLaunch")

    init(dependencies: KioskDependencies) {
        self.dependencies = dependencies
        self.household = dependencies.household
    }

    // MARK: KioskPipeline

    var householdState: HouseholdState { household.state }

    func showPairingCode() { household.requestExtraPairing() }

    func dismissPairingCode() { household.dismissExtraPairing() }

    func noteEvents() -> AsyncStream<NoteEvent> { noteHub.events() }

    func captionNow() { dependencies.gate.requestForced() }

    func wallWords(hungPhotoId: String?, isNight: Bool) -> KioskMessage? {
        let list = photos ?? []
        let ids = list.map(\.id)
        let notes = wallNotes(photos: list, wallIds: ids, sample: showsSampleFamilyMessage ? sampleFamilyMessage : nil)
        return KioskCore.wallWords(hungPhotoId: hungPhotoId, isNight: isNight, wallIds: ids, notes: notes)
    }

    func decodeWallPhoto(id: String) async -> CGImage? {
        guard let jpeg = photos?.first(where: { $0.id == id })?.jpeg else { return nil }
        return await Task.detached(priority: .userInitiated) {
            decodeSampled(jpeg, reqWidth: wallPhotoDecodePixels, reqHeight: wallPhotoDecodePixels)
        }.value
    }

    func setShowsSampleFamilyMessage(_ shows: Bool) { showsSampleFamilyMessage = shows }

    var debugStatus: String {
        debugStatusLine(
            caption: caption,
            light: roomLight,
            householdError: household.state.lastError,
            cameraError: cameraError,
            ids: "uid \(uidPrefix ?? "-"), household \(household.state.householdId.map { String($0.prefix(6)) } ?? "-")"
        )
    }

    /// The signed-in uid, shortened for the debug line.
    var uidPrefix: String? {
        dependencies.currentUid().map { String($0.prefix(6)) }
    }

    // MARK: State changes (main actor)

    func apply(_ update: RoomLightUpdate) {
        if isDark != update.isDark { isDark = update.isDark }
        if roomLight != update.reading { roomLight = update.reading }
    }

    func setPhotos(_ list: [HomePhoto]) { photos = list }

    func setCameraError(_ message: String?) { cameraError = message }

    func updateCaption(_ change: (CaptionStatus) -> CaptionStatus) { caption = change(caption) }

    static func debugArgument(_ name: String) -> Bool {
        #if DEBUG
            ProcessInfo.processInfo.arguments.contains(name)
        #else
            false
        #endif
    }
}
