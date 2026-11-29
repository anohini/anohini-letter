import Foundation

/// A few strings by key. In the app this is the keychain (this device only; it survives a
/// reinstall, as Firebase Auth's anonymous user does), so the homes stay with the uid.
public protocol StringStorage: Sendable {
    func string(forKey key: String) -> String?
    /// Returns false when the value could not be stored.
    @discardableResult
    func set(_ value: String, forKey key: String) -> Bool
    func removeValue(forKey key: String)
}

/// The homes this phone joined, remembered per uid across restarts.
public protocol HomeStore: Sendable {
    /// The homes stored for `uid`; none when nothing (or another uid's homes) is stored.
    func load(uid: String) -> HomeList
    /// Returns false when the homes could not be stored.
    @discardableResult
    func save(uid: String, homes: HomeList) -> Bool
}

/// The stored record: which uid joined the homes, and the homes in order.
struct StoredHomes: Codable, Equatable {
    static let currentVersion = 1

    let version: Int
    let uid: String
    let homes: [Home]
}

/// `HomeStore` over a `StringStorage`: one JSON record under `homes`. A household stored the
/// single-home way (Android's `familyUid` + `householdId` keys) is moved into the list on
/// first load, labelled "Home". Another uid's record reads as no homes (that uid's homes
/// cannot be read by this one anyway) and is replaced by the next save.
public struct KeyValueHomeStore: HomeStore {
    static let recordKey = "homes"
    static let legacyUidKey = "familyUid"
    static let legacyHouseholdKey = "householdId"

    private let storage: any StringStorage

    public init(storage: any StringStorage) {
        self.storage = storage
    }

    public func load(uid: String) -> HomeList {
        if let json = storage.string(forKey: Self.recordKey) {
            guard let record = Self.decode(json), record.uid == uid else { return HomeList() }
            return HomeList(record.homes.filter { !$0.householdId.isEmpty })
        }
        return migrateLegacy(uid: uid)
    }

    @discardableResult
    public func save(uid: String, homes: HomeList) -> Bool {
        let record = StoredHomes(version: StoredHomes.currentVersion, uid: uid, homes: homes.homes)
        guard let data = try? JSONEncoder().encode(record), let json = String(data: data, encoding: .utf8) else { return false }
        return storage.set(json, forKey: Self.recordKey)
    }

    /// Only a record of a version this app knows; anything else is no homes.
    private static func decode(_ json: String) -> StoredHomes? {
        guard let record = try? JSONDecoder().decode(StoredHomes.self, from: Data(json.utf8)),
              record.version == StoredHomes.currentVersion
        else { return nil }
        return record
    }

    private func migrateLegacy(uid: String) -> HomeList {
        guard let legacyUid = storage.string(forKey: Self.legacyUidKey),
              let householdId = trimmedOrNil(storage.string(forKey: Self.legacyHouseholdKey)),
              legacyUid == uid
        else { return HomeList() }
        let homes = HomeList().adding(householdId: householdId, label: "")
        if save(uid: uid, homes: homes) {
            storage.removeValue(forKey: Self.legacyUidKey)
            storage.removeValue(forKey: Self.legacyHouseholdKey)
        }
        return homes
    }
}
