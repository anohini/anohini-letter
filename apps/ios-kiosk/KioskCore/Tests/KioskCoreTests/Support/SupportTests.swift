import Foundation
import Testing
@testable import KioskCore

@Suite("timestampParts")
struct TimestampPartsTests {

    @Test("milliseconds keep their precision")
    func precision() {
        #expect(timestampParts(millis: 1_234) == TimestampParts(seconds: 1, nanoseconds: 234_000_000))
        #expect(timestampParts(millis: 1_700_000_000_123) == TimestampParts(seconds: 1_700_000_000, nanoseconds: 123_000_000))
    }

    @Test("zero and whole seconds")
    func whole() {
        #expect(timestampParts(millis: 0) == TimestampParts(seconds: 0, nanoseconds: 0))
        #expect(timestampParts(millis: 5_000) == TimestampParts(seconds: 5, nanoseconds: 0))
    }

    @Test("instants before 1970 floor, keeping nanoseconds non-negative")
    func negative() {
        #expect(timestampParts(millis: -1) == TimestampParts(seconds: -1, nanoseconds: 999_000_000))
        #expect(timestampParts(millis: -1_000) == TimestampParts(seconds: -1, nanoseconds: 0))
    }

    @Test("the wall clock is in epoch milliseconds")
    func wallClock() {
        let before = Int64(Date().timeIntervalSince1970 * 1_000)
        let now = currentTimeMillis()
        #expect(now >= before - 1 && now < before + 60_000)
    }
}

@Suite("describeError")
struct DescribeErrorTests {

    @Test("Objective-C errors keep their domain and code")
    func nsError() {
        let error = NSError(
            domain: "FIRFirestoreErrorDomain",
            code: 7,
            userInfo: [NSLocalizedDescriptionKey: "Missing or insufficient permissions."]
        )
        #expect(describeError(error) == "FIRFirestoreErrorDomain 7: Missing or insufficient permissions.")
    }

    @Test("Swift errors show their type and message")
    func swiftError() {
        #expect(describeError(PairingCodeUnavailableError(attempts: 5)) == "PairingCodeUnavailableError: No free pairing code after 5 attempts.")
    }

    @Test("Swift errors without a description fall back to their value")
    func plainSwiftError() {
        enum Plain: Error { case broken }
        #expect(describeError(Plain.broken) == "Plain: broken")
    }
}
