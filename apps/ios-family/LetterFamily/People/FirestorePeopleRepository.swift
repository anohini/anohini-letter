import FamilyCore
import FirebaseFirestore
import Foundation

/// `households/{id}/people/{personId}` and `households/{id}/portraits/{personId}`, shared with
/// the household's kiosk and the other family phones. Each write carries exactly the keys
/// the rules allow (`personDocument`, `portraitDocument`); a person and their portrait are
/// removed in one batch. The household document gives the kiosk's uid ("Added on the home
/// terminal"). At most four people, so both collections are read whole.
struct FirestorePeopleRepository: PeopleRepository {
    let auth: any FamilyAuth

    /// The home's people, live (unreadable documents skipped).
    func people(householdId: String) -> AsyncThrowingStream<[Person], any Error> {
        snapshotStream(householdCollection(householdId, FirestorePaths.people)) {
            personOrNil(id: $0.documentID, data: plainData($0))
        }
    }

    /// Their portraits, live (unreadable documents skipped).
    func portraits(householdId: String) -> AsyncThrowingStream<[Portrait], any Error> {
        snapshotStream(householdCollection(householdId, FirestorePaths.portraits)) {
            portraitOrNil(id: $0.documentID, data: plainData($0))
        }
    }

    /// The household's kiosk (`households/{id}.kioskUid`); nil when it is not there.
    func kioskUid(householdId: String) async throws -> String? {
        try await firebaseCall {
            let snapshot = try await Firestore.firestore().collection(FirestorePaths.households).document(householdId).getDocument()
            return trimmedOrNil(snapshot.data()?[FirestorePaths.kioskUid] as? String)
        }
    }

    func newPersonId(householdId: String) -> String {
        householdCollection(householdId, FirestorePaths.people).document().documentID
    }

    func addPerson(householdId: String, personId: String, name: String, face: Data) async throws {
        try await firebaseCall {
            let uid = try await auth.currentOrAnonymousUid()
            try await personDoc(householdId, personId).setData(
                personDocument(name: name, face: face, uid: uid, serverTime: FieldValue.serverTimestamp())
            )
        }
    }

    func savePortrait(householdId: String, portrait: Portrait) async throws {
        try await firebaseCall {
            let uid = try await auth.currentOrAnonymousUid()
            try await portraitDoc(householdId, portrait.personId).setData(
                portraitDocument(portrait, uid: uid, serverTime: FieldValue.serverTimestamp())
            )
        }
    }

    func removePerson(householdId: String, personId: String) async throws {
        try await firebaseCall {
            let batch = Firestore.firestore().batch()
            batch.deleteDocument(portraitDoc(householdId, personId))
            batch.deleteDocument(personDoc(householdId, personId))
            try await batch.commit()
        }
    }

    private func personDoc(_ householdId: String, _ personId: String) -> DocumentReference {
        householdCollection(householdId, FirestorePaths.people).document(personId)
    }

    private func portraitDoc(_ householdId: String, _ personId: String) -> DocumentReference {
        householdCollection(householdId, FirestorePaths.portraits).document(personId)
    }
}
