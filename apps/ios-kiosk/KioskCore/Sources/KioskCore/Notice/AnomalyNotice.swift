/// A notice the family should see promptly (Android's `AnomalyNotice`). MVP: late wake-up only.
public struct AnomalyNotice: Equatable, Sendable {
    public enum Kind: String, Sendable {
        case lateWakeUp = "LATE_WAKE_UP"
    }

    /// The document ID (`households/{id}/notices/{id}`), not a field.
    public let id: String
    public let detectedAtMillis: Int64
    public let kind: Kind
    public let message: String

    public init(id: String, detectedAtMillis: Int64, kind: Kind, message: String) {
        self.id = id
        self.detectedAtMillis = detectedAtMillis
        self.kind = kind
        self.message = message
    }
}

/// Field names of `households/{id}/notices/{noticeId}`; the rules require exactly these.
public enum NoticeFields {
    public static let kind = "kind"
    public static let message = "message"
    public static let detectedAt = "detectedAt"
    public static let createdAt = "createdAt"
}

/// Writes one notice document. A notice that already exists counts as written.
public protocol NoticeWriter: Sendable {
    func write(householdId: String, notice: AnomalyNotice) async throws
}
