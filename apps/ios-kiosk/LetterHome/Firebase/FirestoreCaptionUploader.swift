import FirebaseFirestore
import KioskCore

/// Writes one caption as `households/{id}/captions/{entry.id}`, with exactly the fields of
/// Android's `CaptionDocument.kt`. Text only: no image, no URL, ever.
///
/// Firestore offline persistence keeps the write locally and syncs it when the network
/// returns; until the server acknowledges it, this call stays suspended.
@MainActor
final class FirestoreCaptionUploader: CaptionUploader {
    func upload(householdId: String, entry: CaptionEntry) async throws {
        let document = Firestore.firestore()
            .collection(FirestorePaths.households).document(householdId)
            .collection(FirestorePaths.captions).document(entry.id)
        let data: [String: Any] = [
            CaptionFields.text: captionTextForUpload(entry.text),
            CaptionFields.source: entry.source.rawValue,
            CaptionFields.capturedAt: firestoreTimestamp(millis: entry.capturedAtMillis),
            CaptionFields.createdAt: FieldValue.serverTimestamp()
        ]
        try await document.setData(data)
    }
}
