/// Captions kept in memory on the kiosk for the screen (the family reads them from Firestore).
public let maxKioskCaptions = 20

/// Where the last caption's upload stands.
public enum UploadStatus: Equatable, Sendable {
    case none
    case waitingForHousehold
    case uploading
    case sent
    case notSent(SendOutcome)
    case failed(String)
}

/// A note was sent to the family: when, and which side of the hybrid split wrote it. Never
/// its text: the kiosk only says that Ano told the family.
public struct SentNote: Equatable, Sendable {
    public let atMillis: Int64
    public let source: CaptionSource

    public init(atMillis: Int64, source: CaptionSource) {
        self.atMillis = atMillis
        self.source = source
    }
}

/// The caption side of the kiosk screen (Android's `KioskUiState` caption fields).
/// Immutable: every change is a copy.
public struct CaptionStatus: Equatable, Sendable {
    /// Newest first, at most `maxKioskCaptions`.
    public let captions: [CaptionEntry]
    public let isCaptioning: Bool
    public let upload: UploadStatus
    /// Last captioning (or camera) error; cleared by the next caption.
    public let lastError: String?
    /// Debug line only: why the last frame was taken and whether it was sent. Never uploaded.
    public let lastSend: String?
    /// Debug line only: the last scene check (distance, people, posture).
    public let lastScene: String?
    /// The last note sent to the family (time and route only).
    public let lastSent: SentNote?

    public init(
        captions: [CaptionEntry] = [],
        isCaptioning: Bool = false,
        upload: UploadStatus = .none,
        lastError: String? = nil,
        lastSend: String? = nil,
        lastScene: String? = nil,
        lastSent: SentNote? = nil
    ) {
        self.captions = captions
        self.isCaptioning = isCaptioning
        self.upload = upload
        self.lastError = lastError
        self.lastSend = lastSend
        self.lastScene = lastScene
        self.lastSent = lastSent
    }

    /// The newest caption, with its route.
    public var lastCaption: CaptionEntry? { captions.first }

    public func started() -> CaptionStatus {
        copy(isCaptioning: true, lastError: .some(nil))
    }

    public func withCaption(_ entry: CaptionEntry) -> CaptionStatus {
        copy(captions: Array(([entry] + captions).prefix(maxKioskCaptions)), upload: UploadStatus.none, lastError: .some(nil))
    }

    public func withResult(_ result: NoteResult, reason: CaptureReason) -> CaptionStatus {
        let decision = "\(reason.rawValue): \(result.outcome.rawValue) (\(result.outcome.send ? "sent" : "not sent"))"
        let upload: UploadStatus = result.outcome.send ? .waitingForHousehold : .notSent(result.outcome)
        return copy(isCaptioning: false, upload: upload, lastSend: decision, lastScene: .some(result.scene.map(\.detail)))
    }

    public func withNoteSent(_ note: SentNote) -> CaptionStatus {
        copy(lastSent: note)
    }

    public func withUpload(_ upload: UploadStatus) -> CaptionStatus {
        copy(upload: upload)
    }

    public func failed(_ message: String) -> CaptionStatus {
        copy(isCaptioning: false, lastError: .some(message))
    }

    private func copy(
        captions: [CaptionEntry]? = nil,
        isCaptioning: Bool? = nil,
        upload: UploadStatus? = nil,
        lastError: String?? = nil,
        lastSend: String?? = nil,
        lastScene: String?? = nil,
        lastSent: SentNote?? = nil
    ) -> CaptionStatus {
        CaptionStatus(
            captions: captions ?? self.captions,
            isCaptioning: isCaptioning ?? self.isCaptioning,
            upload: upload ?? self.upload,
            lastError: lastError ?? self.lastError,
            lastSend: lastSend ?? self.lastSend,
            lastScene: lastScene ?? self.lastScene,
            lastSent: lastSent ?? self.lastSent
        )
    }
}

/// One line for debug builds (Android's `debugStatus`, plus the scene check and the
/// signed-in ids): the hint or last error, the last send decision, the scene check, the
/// room's light, the daily letter (`LetterStatus.debugText`: counts and days, never its
/// text), the debug clock's choice (`DebugClock.debugText`), and problems.
public func debugStatusLine(
    caption: CaptionStatus,
    light: RoomLightReading,
    letter: String? = nil,
    clock: String? = nil,
    householdError: String?,
    cameraError: String?,
    ids: String?
) -> String {
    let uploadError: String? = if case .failed(let message) = caption.upload { message } else { nil }
    let parts: [String?] = [
        caption.lastError.map { "last error - \($0)" } ?? "tap to caption the next frame",
        caption.lastSend.map { "last \($0)" },
        caption.lastScene.map { "scene \($0)" },
        light.debugText,
        letter,
        clock,
        cameraError.map { "camera - \($0)" },
        householdError.map { "sync - \($0)" },
        uploadError.map { "upload failed - \($0)" },
        ids
    ]
    return "Debug: " + parts.compactMap { $0 }.joined(separator: " | ")
}
