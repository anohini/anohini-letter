import FirebaseFirestore
import KioskCore

/// Real-time listener on the household's photos, newest first, at most `maxFramePhotos`
/// (port of Android's `FirestorePhotoSource`). Read only: the kiosk never writes photos.
/// Malformed documents are skipped; words are read leniently (a malformed field is no
/// words, never a skipped photo). A listener error ends the stream with that error.
struct FirestorePhotoSource: Sendable {
    func photos(householdId: String) -> AsyncThrowingStream<[HomePhoto], any Error> {
        let query = Firestore.firestore()
            .collection(FirestorePaths.households).document(householdId)
            .collection(FirestorePaths.photos)
            .order(by: PhotoFields.addedAt, descending: true)
            .limit(to: maxFramePhotos)
        return AsyncThrowingStream { continuation in
            let registration = query.addSnapshotListener { snapshot, error in
                if let error {
                    continuation.finish(throwing: error)
                } else if let snapshot {
                    continuation.yield(snapshot.documents.compactMap(Self.homePhoto))
                }
            }
            let listener = PhotoListenerHandle(registration)
            continuation.onTermination = { _ in listener.remove() }
        }
    }

    private static func homePhoto(_ document: QueryDocumentSnapshot) -> HomePhoto? {
        let data = document.data()
        guard
            let blob = data[PhotoFields.jpeg] as? Data, !blob.isEmpty,
            let addedAt = data[PhotoFields.addedAt] as? Timestamp
        else { return nil }
        return HomePhoto(
            id: document.documentID,
            jpeg: blob,
            width: (data[PhotoFields.width] as? NSNumber)?.intValue ?? 0,
            height: (data[PhotoFields.height] as? NSNumber)?.intValue ?? 0,
            addedAtMillis: Int64(addedAt.seconds) * 1_000 + Int64(addedAt.nanoseconds / 1_000_000),
            note: photoText(data[PhotoFields.note]),
            from: photoText(data[PhotoFields.from])
        )
    }
}

/// Lets a stream's `onTermination` remove the snapshot listener (safe from any thread).
private final class PhotoListenerHandle: @unchecked Sendable {
    private let registration: any ListenerRegistration

    init(_ registration: any ListenerRegistration) {
        self.registration = registration
    }

    func remove() {
        registration.remove()
    }
}
