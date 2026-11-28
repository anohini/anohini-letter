import FirebaseFirestore
import KioskCore

/// Epoch milliseconds as a Firestore `Timestamp`, without losing milliseconds.
func firestoreTimestamp(millis: Int64) -> Timestamp {
    let parts = timestampParts(millis: millis)
    return Timestamp(seconds: parts.seconds, nanoseconds: parts.nanoseconds)
}
