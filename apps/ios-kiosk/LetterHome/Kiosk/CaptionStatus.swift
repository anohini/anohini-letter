import KioskCore

/// Where the last caption's upload stands.
enum UploadStatus: Equatable, Sendable {
    case none
    case waitingForHousehold
    case uploading
    case sent
    case notSent(SendOutcome)
    case failed(String)
}

/// The caption half of the temporary kiosk screen. Immutable: every change is a copy.
struct CaptionStatus: Equatable, Sendable {
    let lastCaption: CaptionEntry?
    let isCaptioning: Bool
    let upload: UploadStatus
    let lastError: String?

    init(lastCaption: CaptionEntry? = nil, isCaptioning: Bool = false, upload: UploadStatus = .none, lastError: String? = nil) {
        self.lastCaption = lastCaption
        self.isCaptioning = isCaptioning
        self.upload = upload
        self.lastError = lastError
    }

    func started() -> CaptionStatus {
        CaptionStatus(lastCaption: lastCaption, isCaptioning: true, upload: upload, lastError: nil)
    }

    func withCaption(_ entry: CaptionEntry) -> CaptionStatus {
        CaptionStatus(lastCaption: entry, isCaptioning: true, upload: .none, lastError: nil)
    }

    func finished(upload: UploadStatus) -> CaptionStatus {
        CaptionStatus(lastCaption: lastCaption, isCaptioning: false, upload: upload, lastError: lastError)
    }

    func withUpload(_ upload: UploadStatus) -> CaptionStatus {
        CaptionStatus(lastCaption: lastCaption, isCaptioning: isCaptioning, upload: upload, lastError: lastError)
    }

    func failed(_ message: String) -> CaptionStatus {
        CaptionStatus(lastCaption: lastCaption, isCaptioning: false, upload: upload, lastError: message)
    }
}
