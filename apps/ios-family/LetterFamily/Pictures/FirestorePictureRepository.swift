import FamilyCore
import FirebaseFirestore
import Foundation

/// `households/{id}/illustrations/{day}`. Each write carries exactly the keys the rules allow
/// (`illustrationDocument`). The daily pictures are kept live for as many days as the
/// letters, newest day first. Android: `FirestorePictureRepository.kt`.
struct FirestorePictureRepository: PictureRepository {
    let auth: any FamilyAuth
    var limit = letterLimit

    /// The recent daily pictures, live, newest day first.
    func illustrations(householdId: String) -> AsyncThrowingStream<[Illustration], any Error> {
        let query = householdCollection(householdId, FirestorePaths.illustrations)
            .order(by: FieldPath.documentID(), descending: true)
            .limit(to: limit)
        return snapshotStream(query) { illustrationOrNil(id: $0.documentID, data: plainData($0)) }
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

    private func illustrationDoc(_ householdId: String, _ day: LocalDay) -> DocumentReference {
        householdCollection(householdId, FirestorePaths.illustrations).document(day.description)
    }
}
