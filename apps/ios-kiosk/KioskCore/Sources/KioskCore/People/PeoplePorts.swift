import Foundation

/// The home's people and portraits in Firestore (`households/{h}/people`, `portraits`),
/// behind a protocol so `PeopleController` is unit-testable. Writes carry the terminal's uid
/// and the server time, as the rules require.
@MainActor
public protocol PeopleRepository {
    /// The people now, and again on every change (any order). Ends with an error when the listener fails.
    func people(householdId: String) -> AsyncThrowingStream<[Person], any Error>

    /// The portraits now by person ID, and again on every change. Ends with an error when the listener fails.
    func portraits(householdId: String) -> AsyncThrowingStream<[String: Portrait], any Error>

    /// Creates `people/{new ID}` with `face` (consent: the photo was taken with the person's
    /// OK); returns the new ID.
    func addPerson(householdId: String, name: String, face: Data) async throws -> String

    /// Replaces `people/{personId}`'s face with a new one; `name` is the one stored.
    func replaceFace(householdId: String, personId: String, name: String, face: Data) async throws

    /// Writes `portraits/{personId}` (creating or replacing it).
    func savePortrait(householdId: String, personId: String, image: Data, model: String) async throws

    /// Deletes `people/{personId}` and `portraits/{personId}` together.
    func forget(householdId: String, personId: String) async throws
}

/// The cloud image model (Gemini through Firebase AI Logic).
public protocol PortraitPainter: Sendable {
    /// The model's name, stored with each portrait.
    var modelName: String { get }

    /// Draws a portrait from `images` (JPEGs, sent in this order before `prompt`: the face,
    /// then the style reference; `portraitImages`) and `prompt` in one call: the stored JPEG
    /// (1:1, within `maxPortraitJpegBytes`), or nil when the model drew nothing. Never retries.
    func paint(prompt: String, images: [Data]) async throws -> Data?
}
