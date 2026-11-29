import Foundation

/// How many recent notices are kept live; the screen shows those from the last 24 hours.
public let noticeLimit = 10

/// Notices older than this are no longer shown.
public let recentNoticeWindowMillis: Int64 = 24 * 60 * 60 * 1_000

/// A notice the family should see promptly. MVP scope: late wake-up only.
public struct AnomalyNotice: Equatable, Hashable, Sendable, Identifiable {
    public enum Kind: String, Sendable, CaseIterable {
        case lateWakeUp = "LATE_WAKE_UP"
        case nightActivity = "NIGHT_ACTIVITY"
        case notReturned = "NOT_RETURNED"
    }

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

/// One notice document as an `AnomalyNotice`, or nil when it cannot be shown.
public func noticeOrNil(id: String, data: [String: Any]) -> AnomalyNotice? {
    guard let kind = (data[NoticeFields.kind] as? String).flatMap(AnomalyNotice.Kind.init(rawValue:)),
          let message = trimmedOrNil(data[NoticeFields.message] as? String),
          let detectedAt = millisOrNil(data[NoticeFields.detectedAt])
    else { return nil }
    return AnomalyNotice(id: id, detectedAtMillis: detectedAt, kind: kind, message: message)
}

/// Notices detected within `windowMillis` before `nowMillis` (inclusive), newest first.
public func recentNotices(
    _ notices: [AnomalyNotice],
    nowMillis: Int64,
    windowMillis: Int64 = recentNoticeWindowMillis
) -> [AnomalyNotice] {
    notices
        .filter { $0.detectedAtMillis >= nowMillis - windowMillis }
        .sorted { $0.detectedAtMillis > $1.detectedAtMillis }
}

/// "Today, 09:00" / "Yesterday, 09:05".
public func noticeTimeLabel(detectedAtMillis: Int64, nowMillis: Int64, timeZone: TimeZone) -> String {
    let day = LocalDay(millis: detectedAtMillis, timeZone: timeZone)
    let today = LocalDay(millis: nowMillis, timeZone: timeZone)
    return "\(dayLabel(day, today: today)), \(timeLabel(detectedAtMillis, timeZone: timeZone))"
}
