import FamilyCore
import FirebaseFirestore

/// Real-time listener on `households/{id}/captions`, newest first by capture time (Android
/// `FirestoreCaptionFeed`). Documents that cannot be shown are skipped.
struct FirestoreCaptionFeed: CaptionFeed {
    func captions(householdId: String) -> AsyncThrowingStream<[CaptionEntry], any Error> {
        let query = householdCollection(householdId, FirestorePaths.captions)
            .order(by: CaptionFields.capturedAt, descending: true)
            .limit(to: timelineCaptionLimit)
        return snapshotStream(query) { captionEntryOrNil(id: $0.documentID, data: plainData($0)) }
    }
}

/// Real-time listener on `households/{id}/letters`, newest day first (Android
/// `FirestoreLetterFeed`). Ordered by the document ID (yyyy-MM-dd), so a letter missing any
/// field still sorts by its day; letters that cannot be shown are skipped.
struct FirestoreLetterFeed: LetterFeed {
    func letters(householdId: String) -> AsyncThrowingStream<[DailyLetter], any Error> {
        let query = householdCollection(householdId, FirestorePaths.letters)
            .order(by: FieldPath.documentID(), descending: true)
            .limit(to: letterLimit)
        return snapshotStream(query) { letterOrNil(id: $0.documentID, data: plainData($0)) }
    }
}

/// Real-time listener on `households/{id}/notices`, written by the kiosk (Android
/// `FirestoreNoticeFeed`).
struct FirestoreNoticeFeed: NoticeFeed {
    func notices(householdId: String) -> AsyncThrowingStream<[AnomalyNotice], any Error> {
        let query = householdCollection(householdId, FirestorePaths.notices)
            .order(by: NoticeFields.detectedAt, descending: true)
            .limit(to: noticeLimit)
        return snapshotStream(query) { noticeOrNil(id: $0.documentID, data: plainData($0)) }
    }
}
