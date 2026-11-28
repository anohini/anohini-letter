import Testing
@testable import KioskCore

/// SplitMix64: a small deterministic generator for repeatable tests.
struct SeededGenerator: RandomNumberGenerator {
    private var state: UInt64

    init(seed: UInt64) {
        state = seed
    }

    mutating func next() -> UInt64 {
        state &+= 0x9E37_79B9_7F4A_7C15
        var value = state
        value = (value ^ (value >> 30)) &* 0xBF58_476D_1CE4_E5B9
        value = (value ^ (value >> 27)) &* 0x94D0_49BB_1331_11EB
        return value ^ (value >> 31)
    }
}

@Suite("PairingCode")
struct PairingCodeTests {

    @Test("generated codes are always six digits")
    func generatedCodesAreValid() {
        var generator = SeededGenerator(seed: 42)
        for _ in 0..<2_000 {
            #expect(isValidPairingCode(generatePairingCode(using: &generator)))
        }
        #expect(isValidPairingCode(PairingCode.random(nowMillis: 0).code))
    }

    @Test("small numbers are zero padded")
    func zeroPadding() {
        #expect(formatPairingCode(0) == "000000")
        #expect(formatPairingCode(42) == "000042")
        #expect(formatPairingCode(999_999) == "999999")
    }

    @Test("code validity check")
    func validity() {
        #expect(isValidPairingCode("012345"))
        #expect(!isValidPairingCode("12345"))
        #expect(!isValidPairingCode("1234567"))
        #expect(!isValidPairingCode("12a456"))
        #expect(!isValidPairingCode("12 456"))
        #expect(!isValidPairingCode("１２３４５６"))
        #expect(!isValidPairingCode(""))
    }

    @Test("a pairing code rejects an invalid value")
    func rejectsInvalid() {
        #expect(PairingCode(code: "abc", expiresAtMillis: 0) == nil)
        #expect(PairingCode(code: "123456", expiresAtMillis: 0)?.code == "123456")
    }

    @Test("new code expires after the ten minute TTL")
    func ttl() {
        let code = PairingCode.random(nowMillis: 1_000)
        #expect(code.expiresAtMillis == 1_000 + 10 * 60 * 1_000)
    }

    @Test("expiry is inclusive of the expiry instant")
    func expiry() throws {
        let code = try #require(PairingCode(code: "123456", expiresAtMillis: 5_000))
        #expect(!code.isExpired(nowMillis: 4_999))
        #expect(code.isExpired(nowMillis: 5_000))
    }

    @Test("refresh is scheduled a margin before expiry and never negative")
    func refresh() throws {
        let code = try #require(PairingCode(code: "123456", expiresAtMillis: 600_000))
        #expect(code.millisUntilRefresh(nowMillis: 0) == 570_000)
        #expect(code.millisUntilRefresh(nowMillis: 580_000) == 0)
        #expect(code.millisUntilRefresh(nowMillis: 0, marginMillis: 0) == 600_000)
    }

    @Test("display text splits the code into two groups of three")
    func displayText() throws {
        let code = try #require(PairingCode(code: "123456", expiresAtMillis: 0))
        #expect(code.displayText == "123 456")
    }
}

@Suite("issuePairingCode")
struct PairingCodeIssuerTests {

    private func codes(_ values: [String]) -> () -> PairingCode {
        var remaining = values
        return {
            let next = remaining.removeFirst()
            guard let code = PairingCode(code: next, expiresAtMillis: 0) else { preconditionFailure("bad test code") }
            return code
        }
    }

    @Test("first free code is issued")
    func firstFree() async throws {
        let code = try await issuePairingCode(nextCode: codes(["111111"]), tryCreate: { _ in true })
        #expect(code.code == "111111")
    }

    @Test("a collision is retried with a new code")
    func collisionRetried() async throws {
        var tried: [String] = []
        let code = try await issuePairingCode(nextCode: codes(["111111", "222222"])) { candidate in
            tried.append(candidate.code)
            return candidate.code == "222222"
        }
        #expect(code.code == "222222")
        #expect(tried == ["111111", "222222"])
    }

    @Test("gives up after the maximum attempts")
    func givesUp() async {
        var attempts = 0
        await #expect(throws: PairingCodeUnavailableError(attempts: 3)) {
            try await issuePairingCode(maxAttempts: 3, nextCode: codes(["000001", "000002", "000003"])) { _ in
                attempts += 1
                return false
            }
        }
        #expect(attempts == 3)
    }

    @Test("other errors propagate without retrying")
    func otherErrorsPropagate() async {
        var attempts = 0
        await #expect(throws: TestFailure(message: "network")) {
            try await issuePairingCode(nextCode: codes(["000001", "000002"])) { _ in
                attempts += 1
                throw TestFailure(message: "network")
            }
        }
        #expect(attempts == 1)
    }
}
