import Foundation

/// A recent notice and the home it came from. `label` is the home's label when the phone has
/// two or more homes (so the family knows whose home it is), nil with one home.
public struct HomeNotice: Equatable, Hashable, Sendable, Identifiable {
    public let householdId: String
    public let label: String?
    public let notice: AnomalyNotice

    public init(householdId: String, label: String?, notice: AnomalyNotice) {
        self.householdId = householdId
        self.label = label
        self.notice = notice
    }

    public var id: String { "\(householdId)/\(notice.id)" }
}

/// The recent notices of every home (owner, 2026-11-29: a notice from any home shows on top,
/// with the home's label), newest first. `noticesByHome` maps a household ID to its live
/// notices; homes not in `homes` are ignored.
public func noticesAcrossHomes(
    homes: HomeList,
    noticesByHome: [String: [AnomalyNotice]],
    nowMillis: Int64,
    windowMillis: Int64 = recentNoticeWindowMillis
) -> [HomeNotice] {
    let labelled = homes.count > 1
    return homes.homes
        .flatMap { home in
            recentNotices(noticesByHome[home.householdId] ?? [], nowMillis: nowMillis, windowMillis: windowMillis)
                .map { HomeNotice(householdId: home.householdId, label: labelled ? home.label : nil, notice: $0) }
        }
        .sorted { $0.notice.detectedAtMillis > $1.notice.detectedAtMillis }
}

/// What VoiceOver says for a notice: whose home, when, and the kiosk's line.
public func noticeSpoken(_ notice: HomeNotice, nowMillis: Int64, timeZone: TimeZone) -> String {
    let when = noticeTimeLabel(detectedAtMillis: notice.notice.detectedAtMillis, nowMillis: nowMillis, timeZone: timeZone)
    let whose = notice.label.map { "\($0), " } ?? ""
    return "Notice, \(whose)\(when). \(notice.notice.message)"
}

/// A phone number picked from the family's own contacts as a `tel:` URL string: its digits,
/// with a leading "+" kept; nil when no digit is left. No number is ever stored (the
/// "Call" pill on a notice).
public func telURLString(_ number: String) -> String? {
    let trimmed = number.trimmingCharacters(in: .whitespacesAndNewlines)
    let digits = trimmed.filter(\.isASCIIDigit)
    guard !digits.isEmpty else { return nil }
    return "tel:\(trimmed.hasPrefix("+") ? "+" : "")\(digits)"
}
