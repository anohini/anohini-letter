/// Same length as the kiosk's code and the `^[0-9]{6}$` check in the security rules.
public let pairingCodeLength = 6

private let codeGroup = 3

/// Turns what the user typed into the code the rules accept, or nil. Accepts the grouped
/// form shown on the home terminal ("123 456").
public func normalizePairingCode(_ raw: String) -> String? {
    let compact = raw.filter { !$0.isWhitespace }
    guard compact.count == pairingCodeLength, compact.allSatisfy(\.isASCIIDigit) else { return nil }
    return compact
}

/// For the text field: digits only, at most six. Pasting "123 456" works.
public func sanitizePairingCodeInput(_ raw: String) -> String {
    String(raw.filter(\.isASCIIDigit).prefix(pairingCodeLength))
}

/// "123456" shown as "123 456", the way the home terminal displays it.
public func groupedPairingCode(_ digits: String) -> String {
    guard digits.count > codeGroup else { return digits }
    return "\(digits.prefix(codeGroup)) \(digits.dropFirst(codeGroup))"
}
