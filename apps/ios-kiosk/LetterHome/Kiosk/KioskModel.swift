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
    /// Ano's daily letter (notes kept on the kiosk, written at night, sent in the morning); nil: none.
    let letters: DailyLetters?
    /// The last note's route and time (never its text), kept across restarts for the route patch.
    let routeStore: any LastNoteRouteStore
    /// The home's people and their portraits (menu "People"), live while paired; nil: none.
    let people: PeopleController?
    /// Debug builds: the room clock's "Clock: now" / "Clock: 7:05" switch (the daily letter
    /// shares it for its morning time). Nil (release builds): the room's clock is real time.
    let debugClock: DebugClockSwitch?
    /// Monotonic milliseconds (motion sampling, the room's light).
    let clock: @Sendable () -> Int64
    let currentUid: @MainActor () -> String?
}

/// The kiosk's pipeline state holder (port of Android's `KioskViewModel`, without Ano's
/// room): camera frames -> motion and the room's light -> capture gate -> note pipeline ->
/// screen, Ano and Firestore; plus the household session, the photo listener and the late
/// wake-up notice once the household is ready, and Ano's daily letter (every note kept on the
/// kiosk, one letter written at the room's night, sent in its morning; the room posts it).
/// Captioning never depends on the household. The running parts are in
/// `KioskModel+Running.swift` and `KioskModel+Letter.swift`.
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
    /// The daily letter's debug state (counts and days, never its text).
    private(set) var letterStatus: LetterStatus?
    /// Letters delivered to the family since the kiosk started (the room posts one for each).
    private(set) var lettersSent = 0
    /// The last note's route from an earlier run (the route patch until this run's first caption).
    private(set) var earlierNote: WrittenNoteRoute?
    /// What the room's felt clock shows: real time, or (debug, on request) 7:05 running on (`DebugClock`).
    private(set) var roomClock = DebugClock.real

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
    /// The room's phase (night or day) for the daily letter, from the room (`roomPhaseChanged`).
    @ObservationIgnored let roomPhases: AsyncStream<RoomPhase>
    @ObservationIgnored let roomPhaseFeed: AsyncStream<RoomPhase>.Continuation
    @ObservationIgnored var letterTasks: [Task<Void, Never>] = []

    init(dependencies: KioskDependencies) {
        self.dependencies = dependencies
        self.household = dependencies.household
        self.earlierNote = dependencies.routeStore.load()
        self.roomClock = dependencies.debugClock?.clock ?? .real
        (roomPhases, roomPhaseFeed) = AsyncStream.makeStream(of: RoomPhase.self, bufferingPolicy: .bufferingNewest(8))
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

    /// Debug only: the room's clock to 7:05 now (then running on), or back to real time at once.
    func toggleDebugClock() {
        guard let debugClock = dependencies.debugClock else { return }
        roomClock = debugClock.toggle()
        KioskLog.letter.info("Debug: \(roomClock.debugText)")
    }

    var debugStatus: String {
        debugStatusLine(
            caption: caption,
            light: roomLight,
            letter: letterStatus?.debugText,
            clock: dependencies.debugClock == nil ? nil : roomClock.debugText,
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

    func apply(_ progress: LetterProgress) {
        if letterStatus != progress.status { letterStatus = progress.status }
        if lettersSent != progress.sent { lettersSent = progress.sent }
    }

    static func debugArgument(_ name: String) -> Bool {
        #if DEBUG
            ProcessInfo.processInfo.arguments.contains(name)
        #else
            false
        #endif
    }
}
