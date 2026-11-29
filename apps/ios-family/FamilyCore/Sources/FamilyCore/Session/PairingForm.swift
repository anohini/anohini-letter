/// The pairing screen's form: the code (digits only, at most six) and the label the family
/// gives the home on this phone ("Mom"; blank: "Home"). Immutable.
public struct PairingForm: Equatable, Sendable {
    public let codeInput: String
    public let labelInput: String
    public let isWorking: Bool
    public let message: String?

    public init(codeInput: String = "", labelInput: String = "", isWorking: Bool = false, message: String? = nil) {
        self.codeInput = codeInput
        self.labelInput = labelInput
        self.isWorking = isWorking
        self.message = message
    }

    public var canSubmit: Bool {
        !isWorking && normalizePairingCode(codeInput) != nil
    }

    public func withCode(_ raw: String) -> PairingForm {
        PairingForm(codeInput: sanitizePairingCodeInput(raw), labelInput: labelInput, isWorking: isWorking, message: nil)
    }

    public func withLabel(_ raw: String) -> PairingForm {
        PairingForm(codeInput: codeInput, labelInput: homeLabelInput(raw), isWorking: isWorking, message: message)
    }

    public func submitting() -> PairingForm {
        PairingForm(codeInput: codeInput, labelInput: labelInput, isWorking: true, message: nil)
    }

    public func failed(_ reason: PairingFailure) -> PairingForm {
        PairingForm(codeInput: codeInput, labelInput: labelInput, isWorking: false, message: pairingMessage(reason))
    }
}
