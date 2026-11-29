import Foundation

/// A write still pending after this long is left to Firestore's offline queue (it is sent
/// when the connection is back) and reported as pending.
public let photoUploadTimeoutSeconds = 45.0

/// The picked photo, read and resized right after it is picked (held in memory only), or
/// why it cannot be sent.
public enum PhotoPreparation: Equatable, Sendable {
    case ready(EncodedPhoto)
    case failed(PhotoError)
}

/// Reads the picked photo and resizes it with `encoder` (1280 px, JPEG, no metadata), off the
/// caller's actor. The picked bytes are dropped once resized; nothing is written or uploaded.
/// Never throws.
public func preparePhoto(_ photo: PickedPhoto, encoder: any PhotoEncoder) async -> PhotoPreparation {
    do {
        let data = try await photo.load()
        // Decoding and re-encoding is heavy: never on the caller's (main) actor.
        let encoded = try await Task.detached(priority: .userInitiated) { try encoder.encode(data) }.value
        return .ready(encoded)
    } catch PhotoError.tooLarge {
        return .failed(.tooLarge)
    } catch {
        return .failed(.unreadable)
    }
}

/// Which of the chosen homes the photo reached: written, left to the offline queue (sent when
/// the connection is back), or refused. Household IDs in the order they were sent.
public struct PhotoSendResult: Equatable, Sendable {
    public let sent: [String]
    public let pending: [String]
    public let failed: [String]

    public init(sent: [String] = [], pending: [String] = [], failed: [String] = []) {
        self.sent = sent
        self.pending = pending
        self.failed = failed
    }
}

/// Writes one resized photo to every chosen home, one home after the other (Android
/// `PhotoSender`, for several homes). A refused home does not stop the others. Never throws.
public struct PhotoSender: Sendable {
    private let repository: any PhotoRepository
    private let uploadTimeoutSeconds: Double

    public init(repository: any PhotoRepository, uploadTimeoutSeconds: Double = photoUploadTimeoutSeconds) {
        self.repository = repository
        self.uploadTimeoutSeconds = uploadTimeoutSeconds
    }

    /// Sends `photo` to every home in `householdIds`, with the few words in `note`, if any.
    public func send(_ photo: EncodedPhoto, to householdIds: [String], note: PhotoNote?) async -> PhotoSendResult {
        var outcomes: [(householdId: String, outcome: WriteOutcome)] = []
        for householdId in householdIds {
            outcomes.append((householdId, await write(photo, to: householdId, note: note)))
        }
        func ids(_ outcome: WriteOutcome) -> [String] {
            outcomes.filter { $0.outcome == outcome }.map(\.householdId)
        }
        return PhotoSendResult(sent: ids(.written), pending: ids(.pending), failed: ids(.refused))
    }

    private enum WriteOutcome {
        case written
        case pending
        case refused
    }

    private func write(_ photo: EncodedPhoto, to householdId: String, note: PhotoNote?) async -> WriteOutcome {
        do {
            let written: Bool? = try await withTimeoutOrNil(seconds: uploadTimeoutSeconds) { [repository] in
                try await repository.add(householdId: householdId, photo: photo, note: note)
                return true
            }
            return written == nil ? .pending : .written
        } catch {
            return .refused
        }
    }
}

/// One calm sentence per kind of result, naming the one home ("Sent to Mom.") or counting
/// the frames ("Sent to 2 home frames."), e.g. "Sent to Mom. Couldn't send to Dad. Please
/// try again."
public func photoSendMessage(_ result: PhotoSendResult, homes: [Home]) -> String {
    func reached(_ ids: [String]) -> String {
        guard ids.count == 1 else { return "\(ids.count) home frames" }
        return homes.first { $0.householdId == ids[0] }?.label ?? "the home frame"
    }
    return [
        result.sent.isEmpty ? nil : "Sent to \(reached(result.sent)).",
        result.pending.isEmpty ? nil : "Will reach \(reached(result.pending)) when the connection is back.",
        result.failed.isEmpty ? nil : "Couldn't send to \(reached(result.failed)). Please try again."
    ]
    .compactMap { $0 }
    .joined(separator: " ")
}

/// Why a picked photo cannot be sent.
public func photoPrepareMessage(_ error: PhotoError) -> String {
    switch error {
    case .tooLarge: "This photo is too large to send, even after resizing."
    case .unreadable: "This photo couldn't be opened."
    }
}

public let photoRemovedText = "Photo removed from the home frame."
public let photoRemovePendingText = "The photo will be removed when the connection is back."
public let photoRemoveFailedText = "Couldn't remove the photo. Please try again."

/// A photo removal still unconfirmed after this long is reported as pending.
public let photoDeleteTimeoutSeconds = 15.0
