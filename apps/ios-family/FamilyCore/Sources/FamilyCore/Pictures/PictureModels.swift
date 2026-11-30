import Foundation

/*
 * Ano's illustration (docs/experience.md section 7): each person's portrait (their
 * illustrated character, drawn from the face photo they agreed to), and one cloud-drawn
 * picture per letter from the letter's checked scene and the portraits of the people it
 * names. Ports to Firebase and to the image model, so the flows are unit-testable.
 * Implementations throw only `RemoteFailure`. Android: `pictures/PicturePorts.kt`.
 */

/// Which picture is drawn: a person's portrait (square) or a day's scene (4:3).
public enum PictureKind: Sendable, Equatable {
    case portrait
    case scene
}

/// Everything that goes to the image model: the reference images (JPEG), in order, then the
/// fixed-template prompt. For a portrait they are the style reference drawing, then the
/// person's face photo (`portraitPaintRequest`); for a day they are the portraits of the
/// people in the scene (none for a scene without people), never the style reference.
/// Nothing else (no names, no letter text, no notes, no camera image) is ever sent.
public struct PaintRequest: Sendable, Equatable {
    public let kind: PictureKind
    public let prompt: String
    public let references: [Data]

    public init(kind: PictureKind, prompt: String, references: [Data]) {
        self.kind = kind
        self.prompt = prompt
        self.references = references
    }
}

/// The cloud image model, through Firebase AI Logic.
public protocol PicturePainter: Sendable {
    /// The model's name, stored with each daily picture.
    var modelName: String { get }

    /// A JPEG within ``maxPictureJpegBytes``, or nil when the model drew nothing (refused, or text only).
    func paint(_ request: PaintRequest) async throws -> Data?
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
    /// `illustrations/{day}`, or nil when it does not exist yet.
    func findIllustration(householdId: String, day: LocalDay) async throws -> Illustration?

    /// Creates `illustrations/{day}`; denied if it already exists (first writer wins, no update).
    func createIllustration(householdId: String, illustration: Illustration) async throws
}
