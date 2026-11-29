import Foundation

/// A re-encoded photo, ready to write: JPEG without EXIF, within the size limits.
public struct EncodedPhoto: Equatable, Sendable {
    public let jpeg: Data
    public let width: Int
    public let height: Int

    public init(jpeg: Data, width: Int, height: Int) {
        self.jpeg = jpeg
        self.width = width
        self.height = height
    }
}

/// A photo already sent to a home frame (`households/{id}/photos/{photoId}`), with the few
/// words sent with it and the sender's name, if any. Equal by identity and words, not by
/// its bytes.
public struct SentPhoto: Sendable, Identifiable, Hashable {
    public let id: String
    public let addedAtMillis: Int64
    public let jpeg: Data
    public let note: String?
    /// The name the sender typed (`from`), only with words.
    public let from: String?

    public init(id: String, addedAtMillis: Int64, jpeg: Data, note: String? = nil, from: String? = nil) {
        self.id = id
        self.addedAtMillis = addedAtMillis
        self.jpeg = jpeg
        self.note = note
        self.from = from
    }

    public static func == (lhs: SentPhoto, rhs: SentPhoto) -> Bool {
        lhs.id == rhs.id && lhs.addedAtMillis == rhs.addedAtMillis && lhs.note == rhs.note && lhs.from == rhs.from
    }

    public func hash(into hasher: inout Hasher) {
        hasher.combine(id)
        hasher.combine(addedAtMillis)
        hasher.combine(note)
        hasher.combine(from)
    }
}

public enum PhotoError: Error, Equatable, Sendable {
    /// Even at the lowest quality the JPEG is over `maxPhotoBytes`.
    case tooLarge
    /// The picked item could not be opened or decoded as an image.
    case unreadable
}

/// Turns a picked image's bytes into an `EncodedPhoto`. Throws `PhotoError`.
public protocol PhotoEncoder: Sendable {
    func encode(_ data: Data) throws -> EncodedPhoto
}

/// One picked photo: its bytes, loaded on demand (the system picker hands out items, not
/// bytes) and kept no longer than it takes to resize them.
public struct PickedPhoto: Sendable {
    public let load: @Sendable () async throws -> Data

    public init(load: @escaping @Sendable () async throws -> Data) {
        self.load = load
    }
}

/// Firestore access to a household's photos. Implementations throw only `RemoteFailure`.
public protocol PhotoRepository: Sendable {
    /// Writes `photo`, with `note` when the family wrote a few words (`photoNoteFields`).
    func add(householdId: String, photo: EncodedPhoto, note: PhotoNote?) async throws

    /// Every photo sent to the home's frame, newest first (the newest is the one on the frame);
    /// fails with a `RemoteFailure` when the listener breaks.
    func photos(householdId: String) -> AsyncThrowingStream<[SentPhoto], any Error>

    func delete(householdId: String, photoId: String) async throws

    /// Deletes `photoIds` in one batched write, all or none (at most `photoBatchLimit`).
    func delete(householdId: String, photoIds: [String]) async throws
}

/// The sender's name, kept on this phone only and filled in the next time photos are sent.
public protocol SenderNameStore: Sendable {
    func load() -> String?
    /// Remembers `name`; nil forgets it.
    func save(_ name: String?)
}
