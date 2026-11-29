import CoreGraphics
import KioskCore

/// What Ano's room (ROOM) and the kiosk screens (UI) read from the pipeline, and the few
/// things they may ask of it. `KioskModel` conforms. Main actor only; the model is
/// `@Observable`, so SwiftUI views (and `withObservationTracking`) see every change of the
/// properties below.
///
/// - Pairing: `household.visiblePairingCode` (show it while non-nil; `displayText` is
///   "123 456"), `familyMemberCount`, `isExtraPairing` (show Done instead of "Show pairing
///   code"), `lastError` (debug).
/// - Notes: `caption.lastCaption` (`text`, `source`: the route patch), `caption.isCaptioning`,
///   `caption.lastSent` ("Ano told your family", time and route only), `noteEvents()` for
///   Ano: `.writingStarted` -> she writes; `.finished(sent: true)` -> she posts the letter;
///   `.finished(sent: false)` -> she puts the pen down (ROOM's `AutoWriting`).
/// - Photos: `photos` is nil until the first snapshot (the wall-photo restore waits for it),
///   then newest first, at most 30; `wallWords(hungPhotoId:isNight:)` is the felt card's text;
///   `decodeWallPhoto(id:)` decodes one about 1024 px, off the main thread.
/// - Room light: `isDark` (nil until the camera has decided; feed `RoomNight.nightSignal`)
///   and `roomLight` for the debug line.
/// - Daily letter: the room reports its phase (`roomPhaseChanged`: the letter is written
///   once the night has settled and sent in the morning); `lettersSent` counts the letters
///   delivered since start, and the room posts one into the mailbox for each new one
///   (`DailyLetterPost`).
@MainActor
protocol KioskPipeline: AnyObject {
    var householdState: HouseholdState { get }
    func showPairingCode()
    func dismissPairingCode()

    var caption: CaptionStatus { get }
    func noteEvents() -> AsyncStream<NoteEvent>
    /// Debug: caption the next camera frame, bypassing the send policy and throttle.
    func captionNow()

    var photos: [HomePhoto]? { get }
    func wallWords(hungPhotoId: String?, isNight: Bool) -> KioskMessage?
    func decodeWallPhoto(id: String) async -> CGImage?
    /// Debug: the sample family message stands in as the words of every wall photo without its own.
    var showsSampleFamilyMessage: Bool { get }
    func setShowsSampleFamilyMessage(_ shows: Bool)

    var isDark: Bool? { get }
    var roomLight: RoomLightReading { get }

    func roomPhaseChanged(_ phase: RoomPhase)
    var lettersSent: Int { get }

    /// One line for debug builds (decisions, scene check, light, problems, ids).
    var debugStatus: String { get }
}
