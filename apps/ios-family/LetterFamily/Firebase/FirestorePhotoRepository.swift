import FamilyCore
import FirebaseFirestore
import Foundation

/// `households/{id}/photos`: JPEG bytes for the home photo frame (Spark plan, no Cloud
/// Storage), written exactly as Android's `FirestorePhotoRepository` writes them.
struct FirestorePhotoRepository: PhotoRepository {
    let auth: any FamilyAuth

    func add(householdId: String, photo: EncodedPhoto, note: PhotoNote?) async throws {
        let uid = try await auth.currentOrAnonymousUid()
        // Exactly the keys the rules allow for a photo; note and from only with words.
        var fields: [String: Any] = [
            PhotoFields.jpeg: photo.jpeg,
            PhotoFields.width: photo.width,
            PhotoFields.height: photo.height,
            PhotoFields.addedAt: FieldValue.serverTimestamp(),
            PhotoFields.addedBy: uid
        ]
        fields.merge(photoNoteFields(note)) { _, new in new }
        try await firebaseCall {
            try await householdCollection(householdId, FirestorePaths.photos).document().setData(fields)
        }
    }

    /// Every photo of the home (the photos screen lists them all; the newest is on the frame).
    func photos(householdId: String) -> AsyncThrowingStream<[SentPhoto], any Error> {
        let query = householdCollection(householdId, FirestorePaths.photos)
            .order(by: PhotoFields.addedAt, descending: true)
        return snapshotStream(query, map: Self.sentPhoto)
    }

    func delete(householdId: String, photoId: String) async throws {
        try await firebaseCall {
            try await householdCollection(householdId, FirestorePaths.photos).document(photoId).delete()
        }
    }

    /// One batched write (all or none); the rules let any family member delete a photo.
    func delete(householdId: String, photoIds: [String]) async throws {
        guard !photoIds.isEmpty else { return }
        let collection = householdCollection(householdId, FirestorePaths.photos)
        let batch = Firestore.firestore().batch()
        for photoId in photoIds {
            batch.deleteDocument(collection.document(photoId))
        }
        try await firebaseCall {
            try await batch.commit()
        }
    }

    /// A just-sent photo has no server time yet; the local estimate keeps it at the top.
    private static func sentPhoto(_ document: QueryDocumentSnapshot) -> SentPhoto? {
        let data = plainData(document)
        guard let jpeg = data[PhotoFields.jpeg] as? Data, !jpeg.isEmpty else { return nil }
        return SentPhoto(
            id: document.documentID,
            addedAtMillis: millisOrNil(data[PhotoFields.addedAt]) ?? 0,
            jpeg: jpeg,
            note: trimmedOrNil(data[PhotoFields.note] as? String),
            from: trimmedOrNil(data[PhotoFields.from] as? String)
        )
    }
}
