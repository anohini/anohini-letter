import FamilyCore
import Foundation

/// `StringStorage` in the app's keychain (this device only; survives a reinstall), for the
/// homes next to Firebase Auth's anonymous user, so a reinstall that keeps the uid also keeps
/// the homes it joined.
struct KeychainStorage: StringStorage {
    static let homes = KeychainStorage(service: "com.anohini.letter.family.homes")

    let service: String

    func string(forKey key: String) -> String? {
        KeychainString(service: service, account: key).read()
    }

    @discardableResult
    func set(_ value: String, forKey key: String) -> Bool {
        let stored = KeychainString(service: service, account: key).write(value)
        if !stored { FamilyLog.household.warning("Could not keep \(key) in the keychain") }
        return stored
    }

    func removeValue(forKey key: String) {
        KeychainString(service: service, account: key).delete()
    }
}

/// The sender's name typed with photos, in UserDefaults: on this phone only, apart from the
/// homes (forgetting a home keeps it). Android `PrefsSenderNameStore`.
struct DefaultsSenderNameStore: SenderNameStore {
    private static let key = "photoSenderName"

    func load() -> String? {
        trimmedOrNil(UserDefaults.standard.string(forKey: Self.key))
    }

    func save(_ name: String?) {
        if let name {
            UserDefaults.standard.set(name, forKey: Self.key)
        } else {
            UserDefaults.standard.removeObject(forKey: Self.key)
        }
    }
}

/// `StringStorage` in UserDefaults: small things kept on this phone only (the tab chosen last).
struct DefaultsStorage: StringStorage {
    func string(forKey key: String) -> String? {
        UserDefaults.standard.string(forKey: key)
    }

    @discardableResult
    func set(_ value: String, forKey key: String) -> Bool {
        UserDefaults.standard.set(value, forKey: key)
        return true
    }

    func removeValue(forKey key: String) {
        UserDefaults.standard.removeObject(forKey: key)
    }
}
