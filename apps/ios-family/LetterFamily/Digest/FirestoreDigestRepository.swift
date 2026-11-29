import FamilyCore
import FirebaseFirestore
import Foundation

/// `households/{id}/digests/{weekId}` and the caption query that feeds it. The write carries
/// exactly the keys the rules allow (`digestDocument`). Android: `FirestoreDigestRepository.kt`.
struct FirestoreDigestRepository: DigestRepository {
    let auth: any FamilyAuth

    func find(householdId: String, weekId: String) async throws -> WeeklyDigest? {
        try await firebaseCall {
            let snapshot = try await householdCollection(householdId, FirestorePaths.digests).document(weekId).getDocument()
            return snapshot.exists ? digestOrNil(plainData(snapshot)) : nil
        }
    }

    func captionsSince(householdId: String, sinceMillis: Int64) async throws -> [CaptionEntry] {
        try await firebaseCall {
            let snapshot = try await householdCollection(householdId, FirestorePaths.captions)
                .whereField(CaptionFields.capturedAt, isGreaterThanOrEqualTo: Timestamp(date: Date(millis: sinceMillis)))
                .order(by: CaptionFields.capturedAt)
                .limit(to: digestCaptionQueryLimit)
                .getDocuments()
            return snapshot.documents.compactMap { captionEntryOrNil(id: $0.documentID, data: plainData($0)) }
        }
    }

    /// A set on an existing week is an update, which the rules deny: the first phone wins.
    func create(householdId: String, weekId: String, digest: WeeklyDigest) async throws {
        try await firebaseCall {
            let uid = try await auth.currentOrAnonymousUid()
            try await householdCollection(householdId, FirestorePaths.digests).document(weekId).setData(
                digestDocument(
                    digest,
                    weekStart: Timestamp(date: Date(millis: digest.weekStartMillis)),
                    uid: uid,
                    serverTime: FieldValue.serverTimestamp()
                )
            )
        }
    }
}
