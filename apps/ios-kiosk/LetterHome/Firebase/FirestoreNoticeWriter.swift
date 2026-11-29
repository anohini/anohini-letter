import FirebaseFirestore
import KioskCore

/// Creates `households/{id}/notices/{notice.id}` with exactly the fields of Android's
/// `NoticeDocument.kt`. The rules allow create only: writing an existing notice id is an
/// update, which is denied, so PERMISSION_DENIED means "already written" (for example by
/// this kiosk before a restart) and is not an error.
struct FirestoreNoticeWriter: NoticeWriter {
    func write(householdId: String, notice: AnomalyNotice) async throws {
        let document = Firestore.firestore()
            .collection(FirestorePaths.households).document(householdId)
            .collection(FirestorePaths.notices).document(notice.id)
        let data: [String: Any] = [
            NoticeFields.kind: notice.kind.rawValue,
            // Same 280-character limit as captions.
            NoticeFields.message: captionTextForUpload(notice.message),
            NoticeFields.detectedAt: firestoreTimestamp(millis: notice.detectedAtMillis),
            NoticeFields.createdAt: FieldValue.serverTimestamp()
        ]
        do {
            try await document.setData(data)
            KioskLog.household.info("Late wake-up notice written (\(notice.id))")
        } catch let error as NSError where error.domain == FirestoreErrorDomain && error.code == FirestoreErrorCode.permissionDenied.rawValue {
            KioskLog.household.info("Notice \(notice.id) already written")
        }
    }
}
