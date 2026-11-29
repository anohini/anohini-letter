import FamilyCore
import FirebaseFirestore

/// Firestore-backed `PairingRepository`, writing exactly what Android's
/// `FirestorePairingRepository` writes (see `firebase/firestore.rules`).
struct FirestorePairingRepository: PairingRepository {
    func findPairingCode(_ code: String) async throws -> PairingCodeRecord? {
        try await firebaseCall {
            let snapshot = try await Firestore.firestore().collection(FirestorePaths.pairingCodes).document(code).getDocument()
            let data = snapshot.data() ?? [:]
            guard snapshot.exists,
                  let householdId = trimmedOrNil(data[FirestorePaths.householdId] as? String),
                  let expiresAt = data[FirestorePaths.expiresAt] as? Timestamp
            else { return nil }
            return PairingCodeRecord(householdId: householdId, expiresAtMillis: expiresAt.dateValue().millis)
        }
    }

    func joinHousehold(householdId: String, uid: String, code: String) async throws {
        try await firebaseCall {
            // Exactly the keys the rules allow for a family member.
            try await memberDocument(householdId, uid).setData([
                FirestorePaths.role: FirestorePaths.roleFamily,
                FirestorePaths.joinedAt: FieldValue.serverTimestamp(),
                FirestorePaths.code: code
            ])
        }
        FamilyLog.household.info("Joined household \(householdId.prefix(6))...")
    }

    func membership(householdId: String, uid: String) async throws -> Membership {
        do {
            let snapshot = try await firebaseCall { try await memberDocument(householdId, uid).getDocument() }
            return snapshot.exists ? .member : .notMember
        } catch let failure as RemoteFailure where failure.kind == .denied || failure.kind == .notFound {
            // Reading a member doc requires membership: denied means "not a member".
            return .notMember
        }
    }

    private func memberDocument(_ householdId: String, _ uid: String) -> DocumentReference {
        Firestore.firestore().collection(FirestorePaths.households).document(householdId)
            .collection(FirestorePaths.members).document(uid)
    }
}
