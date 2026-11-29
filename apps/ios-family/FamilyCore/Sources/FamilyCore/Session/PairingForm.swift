/// The pairing screen's form: the code (digits only, at most six), the label the family
/// gives the home on this phone ("Mom"; blank: "Home") and, optionally, the home's phone
/// number for "Call" (owner, 2026-11-29: asked together with the name; kept on this phone
/// only, never in Firestore). Immutable.
public struct PairingForm: Equatable, Sendable {
    public let codeInput: String
    public let labelInput: String
    public let phoneInput: String
    public let isWorking: Bool
    public let message: String?

    public init(codeInput: String = "", labelInput: String = "", phoneInput: String = "", isWorking: Bool = false, message: String? = nil) {
        self.codeInput = codeInput
        self.labelInput = labelInput
        self.phoneInput = phoneInput
        self.isWorking = isWorking
        self.message = message
    }

    public var canSubmit: Bool {
        !isWorking && normalizePairingCode(codeInput) != nil
    }

    /// The number to keep for the new home once paired: nil when blank or not dialable.
    public var phoneToKeep: String? {
        trimmedOrNil(phoneInput).flatMap { telURLString($0) == nil ? nil : $0 }
    }

    public func withCode(_ raw: String) -> PairingForm {
        PairingForm(codeInput: sanitizePairingCodeInput(raw), labelInput: labelInput, phoneInput: phoneInput, isWorking: isWorking, message: nil)
    }

    public func withLabel(_ raw: String) -> PairingForm {
        PairingForm(codeInput: codeInput, labelInput: homeLabelInput(raw), phoneInput: phoneInput, isWorking: isWorking, message: message)
    }

    public func withPhone(_ raw: String) -> PairingForm {
        PairingForm(codeInput: codeInput, labelInput: labelInput, phoneInput: phoneNumberInput(raw), isWorking: isWorking, message: message)
    }

    public func submitting() -> PairingForm {
        PairingForm(codeInput: codeInput, labelInput: labelInput, phoneInput: phoneInput, isWorking: true, message: nil)
    }

    public func failed(_ reason: PairingFailure) -> PairingForm {
        PairingForm(codeInput: codeInput, labelInput: labelInput, phoneInput: phoneInput, isWorking: false, message: pairingMessage(reason))
    }
}

/// Paired: the number typed with the name is kept for the new home in `store` (this phone
/// only). A blank number keeps none and leaves a number the home already had.
public func keepPairedNumber(_ form: PairingForm, householdId: String, store: any PhoneNumberStore) {
    guard let number = form.phoneToKeep else { return }
    store.save(householdId: householdId, number: number)
}

/// Above the number field on the pairing screen: "Mom's phone number".
public func pairingPhoneLabel(_ labelInput: String) -> String {
    trimmedOrNil(labelInput).map { "\(possessive($0)) phone number" } ?? "Phone number"
}

/// The number field's placeholder on the pairing screen.
public let pairingPhonePlaceholder = "Phone number for Call"
