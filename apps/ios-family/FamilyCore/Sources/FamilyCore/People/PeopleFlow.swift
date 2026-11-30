import Foundation

/// A person write still pending after this long is left to Firestore's offline queue (the
/// listener shows it from this phone's cache meanwhile) and taken as done.
public let personWriteTimeoutSeconds = 15.0

/// How adding a person ended.
public enum PersonAddOutcome: Sendable, Equatable {
    /// Written (or left to the offline queue); its portrait can be drawn now.
    case added(Person)
    case invalidName
    case nameTaken
    case full
    /// The face is not a JPEG within the rules' 300,000 characters.
    case faceUnusable
    case failed(RemoteErrorKind)
}

/// How drawing a person's portrait ended.
public enum PortraitDrawOutcome: Sendable, Equatable {
    case drawn(Portrait)
    /// The model drew nothing (it refused, or answered in words only).
    case noImage
    case failed(RemoteErrorKind)
}

/// A home's people, from a family phone: add a person (the name and the photo given with
/// their OK), draw their portrait in the cloud from the stored face (again, on "Draw again"),
/// and remove them with their portrait. Only the style reference, the face and the portrait
/// template go to the image model: never the name. Never throws.
public struct PeopleFlow: Sendable {
    private let repository: any PeopleRepository
    private let painter: any PicturePainter
    /// The drawing every portrait copies (`bundledPortraitStyleReference` in the app); without
    /// it no portrait is drawn, as the prompt speaks of it.
    private let styleReference: Data?
    private let writeTimeoutSeconds: Double

    public init(
        repository: any PeopleRepository,
        painter: any PicturePainter,
        styleReference: Data?,
        writeTimeoutSeconds: Double = personWriteTimeoutSeconds
    ) {
        self.repository = repository
        self.painter = painter
        self.styleReference = styleReference
        self.writeTimeoutSeconds = writeTimeoutSeconds
    }

    /// Writes `people/{id}` with consent, after checking the home's list (`people`) and the face.
    public func add(householdId: String, rawName: String, face: EncodedPhoto, people: [Person]) async -> PersonAddOutcome {
        let name: String
        switch checkNewPerson(rawName: rawName, people: people) {
        case let .ok(checked): name = checked
        case .invalidName: return .invalidName
        case .nameTaken: return .nameTaken
        case .full: return .full
        }
        guard isStorableFace(face.jpeg) else { return .faceUnusable }
        let personId = repository.newPersonId(householdId: householdId)
        do {
            _ = try await withTimeoutOrNil(seconds: writeTimeoutSeconds) { [repository] in
                try await repository.addPerson(householdId: householdId, personId: personId, name: name, face: face.jpeg)
                return true
            }
            return .added(Person(id: personId, name: name, face: face.jpeg, addedBy: ""))
        } catch {
            return .failed(error.remoteFailure.kind)
        }
    }

    /// Sends the person's stored face, then the style reference, with the portrait template
    /// (1:1) and stores the drawing as `portraits/{id}` (replacing an older one).
    public func drawPortrait(householdId: String, person: Person) async -> PortraitDrawOutcome {
        guard let styleReference else { return .failed(.other) }
        do {
            let request = portraitPaintRequest(styleReference: styleReference, face: person.face)
            guard let jpeg = try await painter.paint(request) else { return .noImage }
            // Removed meanwhile (the caller cancels): no portrait without its person.
            try Task.checkCancellation()
            let portrait = Portrait(personId: person.id, jpeg: jpeg, model: painter.modelName)
            _ = try await withTimeoutOrNil(seconds: writeTimeoutSeconds) { [repository] in
                try await repository.savePortrait(householdId: householdId, portrait: portrait)
                return true
            }
            return .drawn(portrait)
        } catch {
            return .failed(error.remoteFailure.kind)
        }
    }

    /// True when the person and their portrait are gone (or left to the offline queue).
    public func remove(householdId: String, personId: String) async -> Bool {
        do {
            _ = try await withTimeoutOrNil(seconds: writeTimeoutSeconds) { [repository] in
                try await repository.removePerson(householdId: householdId, personId: personId)
                return true
            }
            return true
        } catch {
            return false
        }
    }
}
