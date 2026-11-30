import FirebaseAuth
import FirebaseFirestore
import KioskCore

/// A write the rules would refuse, caught before it is sent.
enum PeopleWriteError: Error, LocalizedError {
    case notSignedIn
    case tooLarge

    var errorDescription: String? {
        switch self {
        case .notSignedIn: "The terminal is not signed in."
        case .tooLarge: "The picture is too large to store."
        }
    }
}

/// Firestore-backed `PeopleRepository`: `households/{h}/people/{personId}` and
/// `portraits/{personId}`, exactly as `firebase/firestore.rules` requires (the terminal's
/// uid and the server time on every write). The person writes and the forget are queued
/// with Firestore and return at once (seen by the listeners right away, also offline; a
/// refused one is logged and the listeners undo it); a portrait is written once drawn, and
/// awaited. Malformed documents are skipped.
@MainActor
final class FirestorePeopleRepository: PeopleRepository {
    private var db: Firestore { Firestore.firestore() }

    private func household(_ householdId: String) -> DocumentReference {
        db.collection(FirestorePaths.households).document(householdId)
    }

    // MARK: Listeners

    func people(householdId: String) -> AsyncThrowingStream<[Person], any Error> {
        let query = household(householdId).collection(FirestorePaths.people)
        return AsyncThrowingStream { continuation in
            let registration = query.addSnapshotListener { snapshot, error in
                if let error {
                    continuation.finish(throwing: error)
                } else if let snapshot {
                    continuation.yield(snapshot.documents.compactMap(Self.person))
                }
            }
            let listener = PeopleListenerHandle(registration)
            continuation.onTermination = { _ in listener.remove() }
        }
    }

    func portraits(householdId: String) -> AsyncThrowingStream<[String: Portrait], any Error> {
        let query = household(householdId).collection(FirestorePaths.portraits)
        return AsyncThrowingStream { continuation in
            let registration = query.addSnapshotListener { snapshot, error in
                if let error {
                    continuation.finish(throwing: error)
                } else if let snapshot {
                    let portraits = snapshot.documents.compactMap(Self.portrait)
                    continuation.yield(Dictionary(portraits.map { ($0.personId, $0) }) { first, _ in first })
                }
            }
            let listener = PeopleListenerHandle(registration)
            continuation.onTermination = { _ in listener.remove() }
        }
    }

    /// A pending write's server time is estimated, so a new person sorts last at once.
    private static func person(_ document: QueryDocumentSnapshot) -> Person? {
        let data = document.data(with: .estimate)
        guard let name = data[PersonFields.name] as? String, !name.isEmpty,
              let face = decodeJpegBase64(data[PersonFields.face], maxChars: maxFaceBase64Chars)
        else { return nil }
        return Person(
            id: document.documentID,
            name: name,
            face: face,
            addedAtMillis: (data[PersonFields.addedAt] as? Timestamp).map(epochMillis) ?? currentTimeMillis(),
            addedBy: data[PersonFields.addedBy] as? String ?? ""
        )
    }

    private static func portrait(_ document: QueryDocumentSnapshot) -> Portrait? {
        let data = document.data(with: .estimate)
        guard let image = decodeJpegBase64(data[PortraitFields.image], maxChars: maxPortraitBase64Chars) else { return nil }
        return Portrait(
            personId: document.documentID,
            image: image,
            createdAtMillis: (data[PortraitFields.createdAt] as? Timestamp).map(epochMillis) ?? currentTimeMillis()
        )
    }

    // MARK: Writes

    func addPerson(householdId: String, name: String, face: Data) async throws -> String {
        let document = household(householdId).collection(FirestorePaths.people).document()
        write(document, try personData(name: name, face: face), what: "Person")
        return document.documentID
    }

    func replaceFace(householdId: String, personId: String, name: String, face: Data) async throws {
        let document = household(householdId).collection(FirestorePaths.people).document(personId)
        write(document, try personData(name: name, face: face), what: "New photo")
    }

    func savePortrait(householdId: String, personId: String, image: Data, model: String) async throws {
        let text = encodeJpegBase64(image)
        guard text.count <= maxPortraitBase64Chars else { throw PeopleWriteError.tooLarge }
        let data: [String: Any] = [
            PortraitFields.image: text,
            PortraitFields.createdAt: FieldValue.serverTimestamp(),
            PortraitFields.createdBy: try uid(),
            PortraitFields.model: model
        ]
        try await household(householdId).collection(FirestorePaths.portraits).document(personId).setData(data)
    }

    func forget(householdId: String, personId: String) async throws {
        let batch = db.batch()
        batch.deleteDocument(household(householdId).collection(FirestorePaths.people).document(personId))
        batch.deleteDocument(household(householdId).collection(FirestorePaths.portraits).document(personId))
        commit(batch, id: personId.prefix(6))
    }

    /// Queues the batch; a refusal is logged.
    private func commit(_ batch: WriteBatch, id: Substring) {
        batch.commit { error in
            if let error {
                KioskLog.people.warning("Forget was refused (\(id)): \(describeError(error))")
            }
        }
    }

    /// The person document the rules expect: consent at the shot, the server time, this terminal's uid.
    private func personData(name: String, face: Data) throws -> [String: Any] {
        let text = encodeJpegBase64(face)
        guard text.count <= maxFaceBase64Chars else { throw PeopleWriteError.tooLarge }
        return [
            PersonFields.name: name,
            PersonFields.face: text,
            PersonFields.addedAt: FieldValue.serverTimestamp(),
            PersonFields.addedBy: try uid(),
            PersonFields.consent: true
        ]
    }

    /// Queues `data` for `document`; a refusal is logged (never with the name).
    private func write(_ document: DocumentReference, _ data: [String: Any], what: String) {
        let id = document.documentID.prefix(6)
        document.setData(data) { error in
            if let error {
                KioskLog.people.warning("\(what) was refused (\(id)): \(describeError(error))")
            }
        }
    }

    private func uid() throws -> String {
        guard let uid = Auth.auth().currentUser?.uid else { throw PeopleWriteError.notSignedIn }
        return uid
    }
}

/// Lets a stream's `onTermination` remove the snapshot listener (safe from any thread).
private final class PeopleListenerHandle: @unchecked Sendable {
    private let registration: any ListenerRegistration

    init(_ registration: any ListenerRegistration) {
        self.registration = registration
    }

    func remove() {
        registration.remove()
    }
}
