import FirebaseFirestore
import KioskCore

/// Firestore-backed `HouseholdRepository`, writing exactly what Android's
/// `FirestoreHouseholdRepository` writes (see `firebase/firestore.rules`).
@MainActor
final class FirestoreHouseholdRepository: HouseholdRepository {
    private var db: Firestore { Firestore.firestore() }

    func createHousehold(kioskUid: String) async throws -> String {
        let household = db.collection(FirestorePaths.households).document()
        let householdId = household.documentID
        let kioskMember = household.collection(FirestorePaths.members).document(kioskUid)
        // One batch, so a household never exists without its kiosk member.
        let batch = db.batch()
        batch.setData(
            [
                FirestorePaths.kioskUid: kioskUid,
                FirestorePaths.createdAt: FieldValue.serverTimestamp()
            ],
            forDocument: household
        )
        batch.setData(
            [
                FirestorePaths.role: FirestorePaths.roleKiosk,
                FirestorePaths.joinedAt: FieldValue.serverTimestamp()
            ],
            forDocument: kioskMember
        )
        try await batch.commit()
        KioskLog.household.info("Household created (\(householdId.prefix(6))...)")
        return householdId
    }

    func createPairingCode(householdId: String, kioskUid: String, code: PairingCode) async throws -> Bool {
        let document = db.collection(FirestorePaths.pairingCodes).document(code.code)
        let data: [String: Any] = [
            FirestorePaths.householdId: householdId,
            FirestorePaths.createdBy: kioskUid,
            FirestorePaths.expiresAt: firestoreTimestamp(millis: code.expiresAtMillis)
        ]
        do {
            try await document.setData(data)
            KioskLog.household.info("Pairing code written (household \(householdId.prefix(6))...)")
            return true
        } catch let error as NSError where Self.isPermissionDenied(error) {
            // Writing over an existing code is an update, which the rules deny: that is how
            // a collision shows up. Anything else is a real failure.
            KioskLog.household.info("Pairing code taken or denied; trying another")
            return false
        }
    }

    func deletePairingCode(_ code: String) {
        db.collection(FirestorePaths.pairingCodes).document(code).delete { error in
            if let error {
                KioskLog.household.warning("Pairing code delete failed: \(describeError(error))")
            }
        }
    }

    func familyMemberCount(householdId: String) -> AsyncThrowingStream<Int, any Error> {
        let query = db.collection(FirestorePaths.households).document(householdId)
            .collection(FirestorePaths.members)
            .whereField(FirestorePaths.role, isEqualTo: FirestorePaths.roleFamily)
        return AsyncThrowingStream { continuation in
            let registration = query.addSnapshotListener { snapshot, error in
                if let error {
                    continuation.finish(throwing: error)
                } else if let snapshot {
                    KioskLog.household.info("Family members: \(snapshot.count)")
                    continuation.yield(snapshot.count)
                }
            }
            let listener = ListenerHandle(registration)
            continuation.onTermination = { _ in listener.remove() }
        }
    }

    private static func isPermissionDenied(_ error: NSError) -> Bool {
        error.domain == FirestoreErrorDomain && error.code == FirestoreErrorCode.permissionDenied.rawValue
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
