import Foundation

/*
 * A home's people (owner, 2026-11-30): one list shared by the kiosk and the family phones
 * (`households/{id}/people/{personId}`), each with the face photo the person agreed to, and
 * Ano's portrait of them (`households/{id}/portraits/{personId}`, the same ID), drawn in the
 * cloud from that photo. The kiosk names them in the notes from the face; each day's picture
 * shows the people the letter's scene names, drawn from their portraits. Names never reach
 * a cloud model.
 */

/// A registered person of a home.
public struct Person: Sendable, Identifiable, Equatable {
    /// The Firestore auto ID, also the portrait's.
    public let id: String
    public let name: String
    /// The photo the person agreed to: upright JPEG without metadata, at most ``faceEdgePx``.
    public let face: Data
    /// The uid that added the person: the kiosk's, or a family phone's.
    public let addedBy: String
    /// Nil while the server time is still pending.
    public let addedAtMillis: Int64?

    public init(id: String, name: String, face: Data, addedBy: String, addedAtMillis: Int64? = nil) {
        self.id = id
        self.name = name
        self.face = face
        self.addedBy = addedBy
        self.addedAtMillis = addedAtMillis
    }
}

/// Ano's illustrated character of a person (1:1 JPEG), drawn in the cloud by `model`.
public struct Portrait: Sendable, Equatable {
    public let personId: String
    public let jpeg: Data
    public let model: String

    public init(personId: String, jpeg: Data, model: String) {
        self.personId = personId
        self.jpeg = jpeg
        self.model = model
    }
}

/// Who added a person, for the settings' row ("Added by you").
public enum PersonOrigin: Sendable, Equatable {
    /// This phone's uid.
    case thisPhone
    /// The household's kiosk (`households/{id}.kioskUid`).
    case homeTerminal
    /// Another family phone.
    case family
}

/// Firestore writes the people flow needs. The live listeners are the app's. Implementations
/// throw only `RemoteFailure`.
public protocol PeopleRepository: Sendable {
    /// A new ID for `people/{id}` (a Firestore auto ID), made on the phone.
    func newPersonId(householdId: String) -> String

    /// Creates `people/{personId}` with consent, `addedBy` this phone's uid.
    func addPerson(householdId: String, personId: String, name: String, face: Data) async throws

    /// Creates or replaces `portraits/{personId}`.
    func savePortrait(householdId: String, portrait: Portrait) async throws

    /// Deletes `people/{personId}` and `portraits/{personId}` together.
    func removePerson(householdId: String, personId: String) async throws
}
