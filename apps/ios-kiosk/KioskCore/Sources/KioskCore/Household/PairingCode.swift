public let pairingCodeLength = 6

/// A code is valid for 10 minutes (the security rules cap expiry at 15).
public let pairingCodeTTLMillis: Int64 = 10 * 60 * 1_000

/// A new code replaces the old one this long before expiry, so nobody types a dying code.
public let pairingCodeRefreshMarginMillis: Int64 = 30 * 1_000

private let pairingCodeSpace = 1_000_000

/// A 6-digit code the family app enters to join this kiosk's household.
public struct PairingCode: Equatable, Hashable, Sendable {
    public let code: String
    public let expiresAtMillis: Int64

    /// Nil unless `code` is exactly six ASCII digits.
    public init?(code: String, expiresAtMillis: Int64) {
        guard isValidPairingCode(code) else { return nil }
        self.init(validCode: code, expiresAtMillis: expiresAtMillis)
    }

    private init(validCode: String, expiresAtMillis: Int64) {
        self.code = validCode
        self.expiresAtMillis = expiresAtMillis
    }

    public func isExpired(nowMillis: Int64) -> Bool {
        nowMillis >= expiresAtMillis
    }

    public func millisUntilRefresh(
        nowMillis: Int64,
        marginMillis: Int64 = pairingCodeRefreshMarginMillis
    ) -> Int64 {
        max(0, expiresAtMillis - marginMillis - nowMillis)
    }

    /// "123 456": two groups of three are easier to read across a room.
    public var displayText: String {
        "\(code.prefix(3)) \(code.dropFirst(3))"
    }

    /// A uniform random code, valid for `ttlMillis` from `nowMillis`.
    public static func random<Generator: RandomNumberGenerator>(
        nowMillis: Int64,
        ttlMillis: Int64 = pairingCodeTTLMillis,
        using generator: inout Generator
    ) -> PairingCode {
        PairingCode(validCode: generatePairingCode(using: &generator), expiresAtMillis: nowMillis + ttlMillis)
    }

    /// Production codes: the system generator is cryptographically secure on Apple platforms.
    public static func random(nowMillis: Int64, ttlMillis: Int64 = pairingCodeTTLMillis) -> PairingCode {
        var generator = SystemRandomNumberGenerator()
        return random(nowMillis: nowMillis, ttlMillis: ttlMillis, using: &generator)
    }
}

public func isValidPairingCode(_ code: String) -> Bool {
    code.utf8.count == pairingCodeLength && code.utf8.allSatisfy { $0 >= UInt8(ascii: "0") && $0 <= UInt8(ascii: "9") }
}

/// Uniform 6-digit code, zero padded.
public func generatePairingCode<Generator: RandomNumberGenerator>(using generator: inout Generator) -> String {
    formatPairingCode(Int.random(in: 0..<pairingCodeSpace, using: &generator))
}

/// `value` in 0..<1_000_000 as six digits, zero padded.
func formatPairingCode(_ value: Int) -> String {
    let digits = String(value)
    return String(repeating: "0", count: max(0, pairingCodeLength - digits.count)) + digits
}
