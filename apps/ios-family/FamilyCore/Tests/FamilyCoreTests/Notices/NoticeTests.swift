import Foundation
import Testing
@testable import FamilyCore

@Suite("Notices")
struct NoticeTests {
    private let now = tokyoMillis("2026-11-29", 10, 0)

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
}
