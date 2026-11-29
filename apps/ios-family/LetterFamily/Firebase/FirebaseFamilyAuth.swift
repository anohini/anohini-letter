import FamilyCore
import FirebaseAuth

/// Anonymous sign-in; an existing session (same uid) is reused across restarts. Firebase
/// Auth keeps the user in the keychain, so the uid survives a reinstall; the same uid joins
/// every home this phone pairs with.
struct FirebaseFamilyAuth: FamilyAuth {
    func currentOrAnonymousUid() async throws -> String {
        try await firebaseCall {
            if let uid = Auth.auth().currentUser?.uid { return uid }
            let uid = try await Auth.auth().signInAnonymously().user.uid
            FamilyLog.household.info("Signed in anonymously (uid \(uid.prefix(6))...)")
            return uid
        }
    }
}
