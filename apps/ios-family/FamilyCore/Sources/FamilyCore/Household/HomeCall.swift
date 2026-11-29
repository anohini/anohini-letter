import Foundation

/*
 * "Call Mom" (owner, 2026-11-29): each home's phone number, typed once in the home's
 * settings and kept on this phone only (never in Firestore). Call with a number opens the
 * phone's own call prompt; without one, the settings open at the number field.
 */

/// A phone number takes at most this many characters.
public let phoneNumberMaxChars = 24

/// Under the number field.
public let phoneKeptText = "Kept on this phone only."

/// What the number field keeps of what was typed: digits, "+", "-", "(", ")" and spaces,
/// on one line, at most `phoneNumberMaxChars`.
public func phoneNumberInput(_ raw: String) -> String {
    String(raw.filter { $0.isASCIIDigit || "+-() ".contains($0) }.prefix(phoneNumberMaxChars))
}

/// Each home's number, kept on this phone only.
public protocol PhoneNumberStore: Sendable {
    func load(householdId: String) -> String?
    /// Keeps `number`; nil or blank forgets it.
    func save(householdId: String, number: String?)
}

/// `PhoneNumberStore` over a `StringStorage` (the keychain in the app), one key per home.
public struct KeyValuePhoneNumberStore: PhoneNumberStore {
    private let storage: any StringStorage

    public init(storage: any StringStorage) {
        self.storage = storage
    }

    static func key(_ householdId: String) -> String {
        "phone.\(householdId)"
    }

    public func load(householdId: String) -> String? {
        trimmedOrNil(storage.string(forKey: Self.key(householdId)))
    }

    public func save(householdId: String, number: String?) {
        if let number = trimmedOrNil(number) {
            storage.set(number, forKey: Self.key(householdId))
        } else {
            storage.removeValue(forKey: Self.key(householdId))
        }
    }
}

/// What "Call" does.
public enum CallAction: Equatable, Sendable {
    /// Opens the phone's call prompt with this `tel:` URL.
    case dial(String)
    /// No number yet: the home's settings, at the number field.
    case askForNumber
}

public func callAction(storedNumber: String?) -> CallAction {
    storedNumber.flatMap(telURLString).map(CallAction.dial) ?? .askForNumber
}

/// A phone number as a `tel:` URL string: its digits, with a leading "+" kept; nil when no
/// digit is left.
public func telURLString(_ number: String) -> String? {
    let trimmed = number.trimmingCharacters(in: .whitespacesAndNewlines)
    let digits = trimmed.filter(\.isASCIIDigit)
    guard !digits.isEmpty else { return nil }
    return "tel:\(trimmed.hasPrefix("+") ? "+" : "")\(digits)"
}

/// "Call Mom".
public func callLabel(_ label: String) -> String {
    "Call \(label)"
}

/// "Mom's number for Call".
public func phoneFieldLabel(_ label: String) -> String {
    "\(possessive(label)) number for Call"
}
