import FamilyCore
import FirebaseAuth
import FirebaseFirestore
import Foundation

/*
 * Shared pieces of the Firestore adapters: SDK errors as `RemoteFailure`, documents as
 * plain Foundation values (FamilyCore reads `Date`, never `Timestamp`), and snapshot
 * listeners as async streams.
 */

/// Classifies an SDK error (Android `toFirebaseRemoteFailure`).
func remoteFailure(_ error: any Error) -> RemoteFailure {
    if let failure = error as? RemoteFailure { return failure }
    let nsError = error as NSError
    let detail = describeError(error)
    switch nsError.domain {
    case FirestoreErrorDomain:
        return RemoteFailure(remoteErrorKind(firestoreCode: nsError.code), detail: detail)
    case AuthErrors.domain:
        return RemoteFailure(nsError.code == AuthErrorCode.networkError.rawValue ? .network : .other, detail: detail)
    case NSURLErrorDomain:
        return RemoteFailure(.network, detail: detail)
    default:
        return RemoteFailure(.other, detail: detail)
    }
}

/// Runs a Firebase call and rethrows any failure as a `RemoteFailure`.
func firebaseCall<T>(_ body: () async throws -> T) async throws -> T {
    do {
        return try await body()
    } catch {
        throw remoteFailure(error)
    }
}

/// A document's fields with timestamps as dates (server timestamps not yet written: their
/// local estimate, so a just-sent photo sorts at the top).
func plainData(_ document: DocumentSnapshot) -> [String: Any] {
    (document.data(with: .estimate) ?? [:]).mapValues(plainValue)
}

private func plainValue(_ value: Any) -> Any {
    switch value {
    case let timestamp as Timestamp: timestamp.dateValue()
    case let map as [String: Any]: map.mapValues(plainValue)
    case let list as [Any]: list.map(plainValue)
    default: value
    }
}

/// A query's snapshots as a stream of its mapped documents (unreadable ones are skipped).
/// A listener error ends the stream with a `RemoteFailure`; ending the stream removes the
/// listener.
func snapshotStream<T: Sendable>(
    _ query: Query,
    map: @escaping @Sendable (QueryDocumentSnapshot) -> T?
) -> AsyncThrowingStream<[T], any Error> {
    AsyncThrowingStream { continuation in
        let registration = query.addSnapshotListener { snapshot, error in
            if let error {
                continuation.finish(throwing: remoteFailure(error))
            } else if let snapshot {
                continuation.yield(snapshot.documents.compactMap(map))
            }
        }
        let listener = ListenerHandle(registration)
        continuation.onTermination = { _ in listener.remove() }
    }
}

/// Lets a stream's `onTermination` remove the snapshot listener. Firestore documents
/// `ListenerRegistration.remove()` as safe to call from any thread.
private final class ListenerHandle: @unchecked Sendable {
    private let registration: any ListenerRegistration

    init(_ registration: any ListenerRegistration) {
        self.registration = registration
    }

    func remove() {
        registration.remove()
    }
}

/// `households/{householdId}/{collection}`.
func householdCollection(_ householdId: String, _ collection: String) -> CollectionReference {
    Firestore.firestore().collection(FirestorePaths.households).document(householdId).collection(collection)
}
