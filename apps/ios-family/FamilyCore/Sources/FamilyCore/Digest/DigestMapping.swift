import Foundation

/*
 * `households/{id}/digests/{weekId}` and the caption query that feeds it (see
 * `firebase/firestore.rules`). Times arrive as `Date` (the Firestore adapter turns
 * timestamps into dates, `millisOrNil`). Captions are read with `captionEntryOrNil`.
 * Android: `digest/FirestoreDigestRepository.kt`.
 */

/// Upper bound on notes read for one digest (the kiosk sends at most ~6 an hour).
public let digestCaptionQueryLimit = 1_200

/// Field names of `digests/{weekId}`, written by family members.
public enum DigestFields {
    public static let summary = "summary"
    public static let weekStart = "weekStart"
    public static let captionCount = "captionCount"
    public static let source = "source"
    public static let createdAt = "createdAt"
    public static let createdBy = "createdBy"

    /// The only value the rules accept: the digest is always written in the cloud.
    public static let sourceInCloud = "IN_CLOUD"
}

/// A stored digest document, or nil when it cannot be shown.
public func digestOrNil(_ data: [String: Any]) -> WeeklyDigest? {
    guard let summary = trimmedOrNil(data[DigestFields.summary] as? String),
          let weekStart = millisOrNil(data[DigestFields.weekStart])
    else { return nil }
    let count = (data[DigestFields.captionCount] as? NSNumber)?.intValue ?? 0
    return WeeklyDigest(weekStartMillis: weekStart, summaryText: summary, captionCount: max(count, 0))
}

/// The `digests/{weekId}` write: exactly the keys the rules allow. `weekStart` and `serverTime`
/// are the app's Firestore values (`Timestamp(date:)`, `FieldValue.serverTimestamp()`).
public func digestDocument(_ digest: WeeklyDigest, weekStart: Any, uid: String, serverTime: Any) -> [String: Any] {
    [
        DigestFields.summary: digest.summaryText,
        DigestFields.weekStart: weekStart,
        DigestFields.captionCount: digest.captionCount,
        DigestFields.source: DigestFields.sourceInCloud,
        DigestFields.createdAt: serverTime,
        DigestFields.createdBy: uid
    ]
}
