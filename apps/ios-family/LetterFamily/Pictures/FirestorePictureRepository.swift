import FamilyCore
import FirebaseFirestore
import Foundation

/// `households/{id}/character/main` and `households/{id}/illustrations/{day}`. Each write
/// carries exactly the keys the rules allow (`characterDocument`, `illustrationDocument`).
/// The daily pictures are kept live for as many days as the letters, newest day first.
/// Android: `FirestorePictureRepository.kt`.
struct FirestorePictureRepository: PictureRepository {
    let auth: any FamilyAuth
    var limit = letterLimit

    /// The character, live; nil while there is none. Ends with a `RemoteFailure` when the listener breaks.
    func character(householdId: String) -> AsyncThrowingStream<CharacterImage?, any Error> {
        let document = characterDoc(householdId)
        return AsyncThrowingStream { continuation in
            let registration = document.addSnapshotListener { snapshot, error in
                if let error {
                    continuation.finish(throwing: remoteFailure(error))
                } else if let snapshot {
                    continuation.yield(snapshot.exists ? characterOrNil(plainData(snapshot)) : nil)
                }
            }
            let handle = DocumentListenerHandle(registration)
            continuation.onTermination = { _ in handle.remove() }
        }
    }

    /// The recent daily pictures, live, newest day first.
    func illustrations(householdId: String) -> AsyncThrowingStream<[Illustration], any Error> {
        let query = householdCollection(householdId, FirestorePaths.illustrations)
            .order(by: FieldPath.documentID(), descending: true)
            .limit(to: limit)
        return snapshotStream(query) { illustrationOrNil(id: $0.documentID, data: plainData($0)) }
    }

    func saveCharacter(householdId: String, jpeg: Data) async throws {
        try await firebaseCall {
            let uid = try await auth.currentOrAnonymousUid()
            try await characterDoc(householdId).setData(
                characterDocument(jpeg: jpeg, uid: uid, serverTime: FieldValue.serverTimestamp())
            )
        }
    }

    func removeCharacter(householdId: String) async throws {
        try await firebaseCall { try await characterDoc(householdId).delete() }
    }

    func findIllustration(householdId: String, day: LocalDay) async throws -> Illustration? {
        try await firebaseCall {
            let snapshot = try await illustrationDoc(householdId, day).getDocument()
            return snapshot.exists ? illustrationOrNil(id: snapshot.documentID, data: plainData(snapshot)) : nil
        }
    }

    /// A set on an existing day is an update, which the rules deny: the first phone wins.
    func createIllustration(householdId: String, illustration: Illustration) async throws {
        try await firebaseCall {
            let uid = try await auth.currentOrAnonymousUid()
            try await illustrationDoc(householdId, illustration.day).setData(
                illustrationDocument(illustration, uid: uid, serverTime: FieldValue.serverTimestamp())
            )
        }
    }

    private func characterDoc(_ householdId: String) -> DocumentReference {
        householdCollection(householdId, FirestorePaths.character).document(FirestorePaths.characterMain)
    }

    private func illustrationDoc(_ householdId: String, _ day: LocalDay) -> DocumentReference {
        householdCollection(householdId, FirestorePaths.illustrations).document(day.description)
    }
}

/// Lets a stream's `onTermination` remove a document listener (safe from any thread).
private final class DocumentListenerHandle: @unchecked Sendable {
    private let registration: any ListenerRegistration

    init(_ registration: any ListenerRegistration) {
        self.registration = registration
    }

    func remove() {
        registration.remove()
    }
}
