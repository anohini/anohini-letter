import Foundation

/*
 * Ano's illustration (docs/experience.md section 7): the person's illustrated character,
 * made once from one photo with consent, and one cloud-drawn picture per letter from the
 * letter's checked scene. Ports to Firebase and to the image model, so the flows are
 * unit-testable. Implementations throw only `RemoteFailure`. Android: `pictures/PicturePorts.kt`.
 */

/// Which picture is drawn: the character's portrait (square) or a day's scene (4:3).
public enum PictureKind: Sendable, Equatable {
    case character
    case scene
}

/// Everything that goes to the image model: the fixed-template prompt and one reference
/// image (JPEG). For the character the reference is the one photo; for a day it is the
/// character. Nothing else (no letter text, no notes, no camera image) is ever sent.
public struct PaintRequest: Sendable, Equatable {
    public let kind: PictureKind
    public let prompt: String
    public let referenceJpeg: Data

    public init(kind: PictureKind, prompt: String, referenceJpeg: Data) {
        self.kind = kind
        self.prompt = prompt
        self.referenceJpeg = referenceJpeg
    }
}

/// The cloud image model, through Firebase AI Logic.
public protocol PicturePainter: Sendable {
    /// The model's name, stored with each daily picture.
    var modelName: String { get }

    /// A JPEG within ``maxPictureJpegBytes``, or nil when the model drew nothing (refused, or text only).
    func paint(_ request: PaintRequest) async throws -> Data?
}

/// The person's confirmed illustrated character (`character/main`), as a JPEG.
public struct CharacterImage: Sendable, Equatable {
    public let jpeg: Data

    public init(jpeg: Data) {
        self.jpeg = jpeg
    }
}

/// Ano's picture of a letter's `day` (`illustrations/{day}`), drawn in the cloud by `model`.
/// One per day, so the day is its identity.
public struct Illustration: Sendable, Equatable, Identifiable {
    public let day: LocalDay
    public let jpeg: Data
    public let model: String

    public init(day: LocalDay, jpeg: Data, model: String) {
        self.day = day
        self.jpeg = jpeg
        self.model = model
    }

    public var id: LocalDay { day }
}

/// Firestore writes and reads the picture flows need. The live listeners are the app's.
public protocol PictureRepository: Sendable {
    /// Writes the confirmed character with consent (creates or replaces `character/main`).
    func saveCharacter(householdId: String, jpeg: Data) async throws

    func removeCharacter(householdId: String) async throws

    /// `illustrations/{day}`, or nil when it does not exist yet.
    func findIllustration(householdId: String, day: LocalDay) async throws -> Illustration?

    /// Creates `illustrations/{day}`; denied if it already exists (first writer wins, no update).
    func createIllustration(householdId: String, illustration: Illustration) async throws
}
