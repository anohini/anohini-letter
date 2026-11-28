import FirebaseAuth
import KioskCore

/// Anonymous sign-in; an existing session (same uid) is reused across restarts.
@MainActor
final class FirebaseKioskAuth: KioskAuth {
    /// The signed-in uid, for the debug line.
    var currentUid: String? {
        Auth.auth().currentUser?.uid
    }

    func currentOrAnonymousUid() async throws -> String {
        if let uid = currentUid { return uid }
        let result = try await Auth.auth().signInAnonymously()
        let uid = result.user.uid
        KioskLog.household.info("Signed in anonymously (uid \(uid.prefix(6))...)")
        return uid
    }
}
