import FirebaseFirestore
import KioskCore

/// Epoch milliseconds as a Firestore `Timestamp`, without losing milliseconds.
func firestoreTimestamp(millis: Int64) -> Timestamp {
    let parts = timestampParts(millis: millis)
    return Timestamp(seconds: parts.seconds, nanoseconds: parts.nanoseconds)
}

/// A Firestore `Timestamp` as epoch milliseconds.
func epochMillis(_ timestamp: Timestamp) -> Int64 {
    Int64(timestamp.seconds) * 1_000 + Int64(timestamp.nanoseconds / 1_000_000)
}
