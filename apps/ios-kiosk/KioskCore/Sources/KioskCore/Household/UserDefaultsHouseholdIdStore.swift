import Foundation

/// Remembers this kiosk's household (and the uid that owns it) in UserDefaults,
/// like Android's `PrefsHouseholdIdStore`.
@MainActor
public final class UserDefaultsHouseholdIdStore: HouseholdIdStore {
    public static let kioskUidKey = "household.kioskUid"
    public static let householdIdKey = "household.householdId"

    private let defaults: UserDefaults

    public init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func load() -> StoredHousehold? {
        guard
            let uid = defaults.string(forKey: Self.kioskUidKey),
            let householdId = defaults.string(forKey: Self.householdIdKey)
        else { return nil }
        return StoredHousehold(kioskUid: uid, householdId: householdId)
    }

    public func save(_ household: StoredHousehold) {
        defaults.set(household.kioskUid, forKey: Self.kioskUidKey)
        defaults.set(household.householdId, forKey: Self.householdIdKey)
    }
}
