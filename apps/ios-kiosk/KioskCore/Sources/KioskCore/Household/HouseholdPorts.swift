/// Firebase Anonymous Auth, behind a protocol so the session logic is unit-testable.
@MainActor
public protocol KioskAuth {
    /// The signed-in user's uid, signing in anonymously first if needed.
    func currentOrAnonymousUid() async throws -> String
}

/// Firestore access for the kiosk's household and pairing codes.
@MainActor
public protocol HouseholdRepository {
    /// Creates `households/{id}` and the kiosk's own member doc; returns the new ID.
    func createHousehold(kioskUid: String) async throws -> String

    /// Writes `pairingCodes/{code}`; returns false when that code is already taken.
    func createPairingCode(householdId: String, kioskUid: String, code: PairingCode) async throws -> Bool

    /// Best effort, fire and forget: an unused code also dies by expiry.
    func deletePairingCode(_ code: String)

    /// Emits the number of members with role "family" now, and again on every change.
    /// Ends with an error when the listener fails.
    func familyMemberCount(householdId: String) -> AsyncThrowingStream<Int, any Error>
}

/// Uploads one caption (text only) to `households/{id}/captions`.
@MainActor
public protocol CaptionUploader {
    func upload(householdId: String, entry: CaptionEntry) async throws
}

/// The household this kiosk created, remembered across restarts.
public struct StoredHousehold: Equatable, Sendable {
    public let kioskUid: String
    public let householdId: String

    public init(kioskUid: String, householdId: String) {
        self.kioskUid = kioskUid
        self.householdId = householdId
    }
}

@MainActor
public protocol HouseholdIdStore {
    func load() -> StoredHousehold?
    func save(_ household: StoredHousehold)
}
