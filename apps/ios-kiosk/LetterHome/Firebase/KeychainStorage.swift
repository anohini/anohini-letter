import KioskCore

/// `StringStorage` in the app's keychain (this device only; survives a reinstall), for the
/// household record next to Firebase Auth's anonymous user.
struct KeychainStorage: StringStorage {
    static let household = KeychainStorage(service: "com.anohini.letter.kiosk.household")

    let service: String

    func string(forKey key: String) -> String? {
        KeychainString(service: service, account: key).read()
    }

    @discardableResult
    func set(_ value: String, forKey key: String) -> Bool {
        let stored = KeychainString(service: service, account: key).write(value)
        if !stored { KioskLog.household.warning("Could not keep \(key) in the keychain") }
        return stored
    }
}
