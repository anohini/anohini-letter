import Foundation

/// At most this many people per home (Android's face collage limit, `MAX_FACES`).
public let maxPeople = 4

/// One person of the home (`households/{h}/people/{personId}`): one list shared by the
/// terminal and the family phones. `face` is the photo the person agreed to (a JPEG), kept
/// in Firestore for their portrait; it is never sent anywhere but the image model.
public struct Person: Equatable, Sendable, Identifiable {
    public let id: String
    public let name: String
    public let face: Data
    public let addedAtMillis: Int64
    public let addedBy: String

    public init(id: String, name: String, face: Data, addedAtMillis: Int64, addedBy: String) {
        self.id = id
        self.name = name
        self.face = face
        self.addedAtMillis = addedAtMillis
        self.addedBy = addedBy
    }
}

/// A person's portrait (`households/{h}/portraits/{personId}`, same ID as the person): Ano's
/// illustrated character of them, a JPEG drawn in the cloud.
public struct Portrait: Equatable, Sendable {
    public let personId: String
    public let image: Data
    public let createdAtMillis: Int64

    public init(personId: String, image: Data, createdAtMillis: Int64) {
        self.personId = personId
        self.image = image
        self.createdAtMillis = createdAtMillis
    }
}

/// The people in the order they were added (then by ID, so the order never flickers).
public func sortedPeople(_ people: [Person]) -> [Person] {
    people.sorted { ($0.addedAtMillis, $0.id) < ($1.addedAtMillis, $1.id) }
}

/// The person called `name`, ignoring case.
public func person(named name: String, in people: [Person]) -> Person? {
    people.first { isSamePersonName($0.name, name) }
}

/// What "Take photo" will do with a typed name, before the camera is asked.
public enum AddPlan: Equatable, Sendable {
    /// Not a name (`sanitizePersonName`): nothing happens.
    case invalidName
    /// A new name, but the home already has `maxPeople`.
    case full
    /// A new person called `name` (trimmed).
    case add(name: String)
    /// The same name (in any case) as `person`: their photo is replaced, their name kept as stored.
    case replace(Person)
}

/// Android's registration rules: a valid name; the same name (in any case) replaces that
/// person's photo, so names stay unique; a new name only while the home has room.
public func addPlan(rawName: String, people: [Person]) -> AddPlan {
    guard let name = sanitizePersonName(rawName) else { return .invalidName }
    if let existing = person(named: name, in: people) { return .replace(existing) }
    return people.count >= maxPeople ? .full : .add(name: name)
}
