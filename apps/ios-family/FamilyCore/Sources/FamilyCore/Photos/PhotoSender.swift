import Foundation

/// The photo picker allows this many at once; extra items are ignored.
public let maxPhotosPerSend = 5

/// A write still pending after this long is left to Firestore's offline queue (it is sent
/// when the connection is back) and reported as pending.
public let photoUploadTimeoutSeconds = 45.0

/// What happened to each photo of one send. A photo sent to several homes counts once, by
/// its worst result there (failed, then pending, then sent).
public struct PhotoSendReport: Equatable, Sendable {
    public let sent: Int
    public let pending: Int
    public let tooLarge: Int
    public let failed: Int

    public init(sent: Int = 0, pending: Int = 0, tooLarge: Int = 0, failed: Int = 0) {
        self.sent = sent
        self.pending = pending
        self.tooLarge = tooLarge
        self.failed = failed
    }

    public static func + (lhs: PhotoSendReport, rhs: PhotoSendReport) -> PhotoSendReport {
        PhotoSendReport(
            sent: lhs.sent + rhs.sent,
            pending: lhs.pending + rhs.pending,
            tooLarge: lhs.tooLarge + rhs.tooLarge,
            failed: lhs.failed + rhs.failed
        )
    }
}

/// Re-encodes the picked photos one by one (once each) and writes each to every chosen home
/// (Android `PhotoSender`, for several homes). Never throws.
public struct PhotoSender: Sendable {
    private let encoder: any PhotoEncoder
    private let repository: any PhotoRepository
    private let uploadTimeoutSeconds: Double

    public init(encoder: any PhotoEncoder, repository: any PhotoRepository, uploadTimeoutSeconds: Double = photoUploadTimeoutSeconds) {
        self.encoder = encoder
        self.repository = repository
        self.uploadTimeoutSeconds = uploadTimeoutSeconds
    }

    /// Sends `photos` to every home in `householdIds`; the few words in `note`, if any, go
    /// with every photo of this send. `onProgress` gets (done, total) photos.
    public func send(
        to householdIds: [String],
        photos: [PickedPhoto],
        note: PhotoNote?,
        onProgress: @escaping @MainActor @Sendable (Int, Int) -> Void
    ) async -> PhotoSendReport {
        let batch = Array(photos.prefix(maxPhotosPerSend))
        guard !householdIds.isEmpty, !batch.isEmpty else { return PhotoSendReport() }
        await onProgress(0, batch.count)
        var report = PhotoSendReport()
        for (index, photo) in batch.enumerated() {
            report = report + (await sendOne(photo, to: householdIds, note: note))
            await onProgress(index + 1, batch.count)
        }
        return report
    }

    private func sendOne(_ photo: PickedPhoto, to householdIds: [String], note: PhotoNote?) async -> PhotoSendReport {
        let encoded: EncodedPhoto
        do {
            let data = try await photo.load()
            let encoder = self.encoder
            // Decoding and re-encoding is heavy: never on the caller's (main) actor.
            encoded = try await Task.detached(priority: .userInitiated) { try encoder.encode(data) }.value
        } catch PhotoError.tooLarge {
            return PhotoSendReport(tooLarge: 1)
        } catch {
            return PhotoSendReport(failed: 1)
        }
        var anyPending = false
        for householdId in householdIds {
            do {
                let written: Bool? = try await withTimeoutOrNil(seconds: uploadTimeoutSeconds) { [repository] in
                    try await repository.add(householdId: householdId, photo: encoded, note: note)
                    return true
                }
                if written == nil { anyPending = true }
            } catch {
                return PhotoSendReport(failed: 1)
            }
        }
        return anyPending ? PhotoSendReport(pending: 1) : PhotoSendReport(sent: 1)
    }
}

/// One calm sentence per kind of result, e.g. "2 photos sent to the home frame." (to one
/// home) or "2 photos sent to 2 home frames." (to several).
public func photoSendMessage(_ report: PhotoSendReport, homeCount: Int = 1) -> String {
    let frames = homeCount > 1 ? "\(homeCount) home frames" : "the home frame"
    return [
        report.sent > 0 ? "\(photos(report.sent)) sent to \(frames)." : nil,
        report.pending > 0 ? "\(photos(report.pending)) will be sent when the connection is back." : nil,
        report.tooLarge > 0 ? "\(photos(report.tooLarge)) \(report.tooLarge == 1 ? "was" : "were") too large to send, even after resizing." : nil,
        report.failed > 0 ? "\(photos(report.failed)) couldn't be sent. Please try again." : nil
    ]
    .compactMap { $0 }
    .joined(separator: " ")
}

private func photos(_ count: Int) -> String {
    count == 1 ? "1 photo" : "\(count) photos"
}

public let photoRemovedText = "Photo removed from the home frame."
public let photoRemovePendingText = "The photo will be removed when the connection is back."
public let photoRemoveFailedText = "Couldn't remove the photo. Please try again."

/// A photo removal still unconfirmed after this long is reported as pending.
public let photoDeleteTimeoutSeconds = 15.0

/// Progress and the last result of sending photos. Immutable.
public struct PhotoSendState: Equatable, Sendable {
    public let isSending: Bool
    public let done: Int
    public let total: Int
    public let message: String?

    public init(isSending: Bool = false, done: Int = 0, total: Int = 0, message: String? = nil) {
        self.isSending = isSending
        self.done = done
        self.total = total
        self.message = message
    }

    public static func started(total: Int) -> PhotoSendState {
        PhotoSendState(isSending: true, total: total)
    }

    public func progressed(done: Int, total: Int) -> PhotoSendState {
        PhotoSendState(isSending: isSending, done: done, total: total, message: message)
    }

    public static func finished(_ message: String) -> PhotoSendState {
        PhotoSendState(message: message)
    }

    public func withMessage(_ message: String) -> PhotoSendState {
        PhotoSendState(isSending: isSending, done: done, total: total, message: message)
    }

    /// "Sending photo 2 of 3..." while sending.
    public var progressText: String {
        "Sending photo \(min(done + 1, total)) of \(total)..."
    }

    /// 0...1 for the progress bar.
    public var fraction: Double {
        total == 0 ? 0 : Double(done) / Double(total)
    }
}
