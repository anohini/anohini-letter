import Foundation

/// Seconds and nanoseconds of an instant, the shape of a Firestore `Timestamp`.
public struct TimestampParts: Equatable, Sendable {
    public let seconds: Int64
    public let nanoseconds: Int32

    public init(seconds: Int64, nanoseconds: Int32) {
        self.seconds = seconds
        self.nanoseconds = nanoseconds
    }
}

/// Splits epoch milliseconds with floor division, so instants before 1970 keep a
/// non-negative nanosecond part (Firestore requires 0...999_999_999). Same as Android's
/// `millisToTimestamp`.
public func timestampParts(millis: Int64) -> TimestampParts {
    let seconds = floorDivide(millis, by: 1_000)
    let remainderMillis = millis - seconds * 1_000
    return TimestampParts(seconds: seconds, nanoseconds: Int32(remainderMillis * 1_000_000))
}

/// Wall-clock epoch milliseconds (the device's local clock, like `System.currentTimeMillis`).
public func currentTimeMillis() -> Int64 {
    Int64((Date().timeIntervalSince1970 * 1_000).rounded(.down))
}

private func floorDivide(_ value: Int64, by divisor: Int64) -> Int64 {
    let quotient = value / divisor
    let hasRemainder = value % divisor != 0
    let signsDiffer = (value < 0) != (divisor < 0)
    return hasRemainder && signsDiffer ? quotient - 1 : quotient
}
