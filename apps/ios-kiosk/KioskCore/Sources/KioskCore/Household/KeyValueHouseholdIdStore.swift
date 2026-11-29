/// A small string storage: the keychain in the app, a dictionary in tests.
public protocol StringStorage {
    func string(forKey key: String) -> String?
    /// Returns false when the value could not be stored.
    @discardableResult
    func set(_ value: String, forKey key: String) -> Bool
}

/// Remembers this kiosk's household (and the uid that owns it) in a `StringStorage`. In the
/// app the storage is the keychain, next to Firebase Auth's anonymous user, so a reinstall
/// that keeps the uid also keeps the household (owner, 2026-11-29). A record found only in
/// the `legacy` store (UserDefaults, phase 1 builds) is moved over on first load.
@MainActor
public final class KeyValueHouseholdIdStore: HouseholdIdStore {
    public static let kioskUidKey = "household.kioskUid"
    public static let householdIdKey = "household.householdId"

    private let storage: any StringStorage
    private let legacy: (any HouseholdIdStore)?

    public init(storage: any StringStorage, legacy: (any HouseholdIdStore)? = nil) {
        self.storage = storage
        self.legacy = legacy
    }

    public func load() -> StoredHousehold? {
        if let uid = storage.string(forKey: Self.kioskUidKey), let householdId = storage.string(forKey: Self.householdIdKey) {
            return StoredHousehold(kioskUid: uid, householdId: householdId)
        }
        guard let migrated = legacy?.load() else { return nil }
        save(migrated)
        return migrated
    }

    public func save(_ household: StoredHousehold) {
        storage.set(household.kioskUid, forKey: Self.kioskUidKey)
        storage.set(household.householdId, forKey: Self.householdIdKey)
    }
}
