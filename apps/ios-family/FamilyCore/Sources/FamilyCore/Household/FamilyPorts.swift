/*
 * Ports to Firebase, behind protocols so the session logic is testable. Implementations
 * throw only `RemoteFailure`.
 */

/// Firebase Anonymous Auth. The same uid joins every home this phone pairs with.
public protocol FamilyAuth: Sendable {
    /// The signed-in user's uid, signing in anonymously first if needed.
    func currentOrAnonymousUid() async throws -> String
}

/// `pairingCodes/{code}` as the family app needs it.
public struct PairingCodeRecord: Equatable, Sendable {
    public let householdId: String
    public let expiresAtMillis: Int64

    public init(householdId: String, expiresAtMillis: Int64) {
        self.householdId = householdId
        self.expiresAtMillis = expiresAtMillis
    }
}

public enum Membership: Equatable, Sendable {
    case member
    case notMember
}

/// Firestore access for joining a household.
public protocol PairingRepository: Sendable {
    /// Reads `pairingCodes/{code}`; nil when it does not exist or is malformed.
    func findPairingCode(_ code: String) async throws -> PairingCodeRecord?

    /// Creates `households/{householdId}/members/{uid}` as a family member, proving `code`.
    func joinHousehold(householdId: String, uid: String, code: String) async throws

    /// Whether `households/{householdId}/members/{uid}` exists (readable only by members):
    /// a denied read is `.notMember`.
    func membership(householdId: String, uid: String) async throws -> Membership
}
