import Foundation
import Testing
@testable import FamilyCore

@Suite("Notices")
struct NoticeTests {
    private let now = tokyoMillis("2026-11-29", 10, 0)
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")

    @Test("reads a late wake-up notice; odd documents are skipped")
    func mapping() {
        let at = Date(millis: tokyoMillis("2026-11-29", 9, 0))
        #expect(noticeOrNil(id: "n1", data: ["kind": "LATE_WAKE_UP", "message": " No movement yet. ", "detectedAt": at])
            == AnomalyNotice(id: "n1", detectedAtMillis: at.millis, kind: .lateWakeUp, message: "No movement yet."))
        #expect(noticeOrNil(id: "n1", data: ["kind": "SOMETHING", "message": "x", "detectedAt": at]) == nil)
        #expect(noticeOrNil(id: "n1", data: ["kind": "LATE_WAKE_UP", "message": " ", "detectedAt": at]) == nil)
        #expect(noticeOrNil(id: "n1", data: ["kind": "LATE_WAKE_UP", "message": "x"]) == nil)
    }

    @Test("only the last 24 hours, newest first")
    func recent() {
        let notices = [notice("old", now - recentNoticeWindowMillis - 1), notice("a", now - 1_000), notice("b", now - recentNoticeWindowMillis)]
        #expect(recentNotices(notices, nowMillis: now).map(\.id) == ["a", "b"])
    }

    @Test("notices from every home, newest first, labelled with two or more homes")
    func acrossHomes() {
        let byHome = [
            "h1": [notice("m", tokyoMillis("2026-11-29", 9, 0))],
            "h2": [notice("d", tokyoMillis("2026-11-29", 9, 5)), notice("old", tokyoMillis("2026-11-27", 9, 0))],
            "gone": [notice("x", now)]
        ]
        let shown = noticesAcrossHomes(homes: HomeList([mom, dad]), noticesByHome: byHome, nowMillis: now)
        #expect(shown.map(\.notice.id) == ["d", "m"])
        #expect(shown.map(\.label) == ["Dad", "Mom"])
        #expect(shown.first?.id == "h2/d")
        let single = noticesAcrossHomes(homes: HomeList([mom]), noticesByHome: byHome, nowMillis: now)
        #expect(single.map(\.label) == [nil])
    }

    @Test("VoiceOver hears whose home and when")
    func spoken() {
        let labelled = HomeNotice(householdId: "h1", label: "Mom", notice: notice("n", tokyoMillis("2026-11-29", 9, 0), "No movement yet."))
        #expect(noticeSpoken(labelled, nowMillis: now, timeZone: tokyo) == "Notice, Mom, Today, 09:00. No movement yet.")
        let plain = HomeNotice(householdId: "h1", label: nil, notice: notice("n", tokyoMillis("2026-11-28", 9, 5), "No movement yet."))
        #expect(noticeSpoken(plain, nowMillis: now, timeZone: tokyo) == "Notice, Yesterday, 09:05. No movement yet.")
    }

    @Test("a picked contact's number becomes a tel URL; nothing dialable is nil")
    func telURL() {
        #expect(telURLString("+81 90-1234-5678") == "tel:+819012345678")
        #expect(telURLString("(03) 1234 5678") == "tel:0312345678")
        #expect(telURLString("call me") == nil)
    }
}
