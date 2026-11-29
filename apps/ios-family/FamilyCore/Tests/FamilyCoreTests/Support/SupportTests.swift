import Foundation
import Testing
@testable import FamilyCore

@Suite("LocalDay")
struct LocalDayTests {
    @Test("parses yyyy-MM-dd strictly")
    func parses() {
        #expect(LocalDay("2026-11-28") == LocalDay(year: 2026, month: 11, day: 28))
        #expect(LocalDay(" 2026-11-28 ")?.description == "2026-11-28")
        #expect(LocalDay("2026-11-31") == nil)
        #expect(LocalDay("2026-02-29") == nil)
        #expect(LocalDay("2028-02-29") != nil)
        #expect(LocalDay("2026-1-28") == nil)
        #expect(LocalDay("26-11-28") == nil)
        #expect(LocalDay("2026/11/28") == nil)
        #expect(LocalDay("") == nil)
        #expect(LocalDay("２０２６-11-28") == nil)
    }

    @Test("orders by date and moves across months and years")
    func ordersAndMoves() {
        #expect(LocalDay("2026-11-28")! < LocalDay("2026-11-29")!)
        #expect(LocalDay("2026-12-31")!.adding(days: 1) == LocalDay("2027-01-01"))
        #expect(LocalDay("2026-03-01")!.adding(days: -1) == LocalDay("2026-02-28"))
    }

    @Test("the local day of a moment follows the time zone")
    func localDayOfMillis() {
        let lateEvening = tokyoMillis("2026-11-28", 23, 30)
        #expect(LocalDay(millis: lateEvening, timeZone: tokyo) == LocalDay("2026-11-28"))
        #expect(LocalDay(millis: lateEvening, timeZone: TimeZone(identifier: "UTC")!) == LocalDay("2026-11-28"))
        #expect(LocalDay(millis: tokyoMillis("2026-11-29", 6, 0), timeZone: TimeZone(identifier: "UTC")!) == LocalDay("2026-11-28"))
    }
}

@Suite("Labels")
struct LabelTests {
    @Test("wake-up times have no leading zero")
    func times() {
        #expect(wakeUpLabel(tokyoMillis("2026-11-28", 6, 40), timeZone: tokyo) == "6:40")
        #expect(wakeUpLabel(tokyoMillis("2026-11-28", 10, 3), timeZone: tokyo) == "10:03")
        #expect(wakeUpLabel(tokyoMillis("2026-11-28", 0, 0), timeZone: tokyo) == "0:00")
    }

    @Test("the clock on notes and the sun tag has no leading zero")
    func clock() {
        #expect(clockLabel(tokyoMillis("2026-11-29", 9, 12), timeZone: tokyo) == "9:12")
        #expect(clockLabel(tokyoMillis("2026-11-29", 21, 5), timeZone: tokyo) == "21:05")
    }

    @Test("Home's date: short weekday, month and day")
    func headerDate() {
        #expect(headerDateLabel(LocalDay("2026-11-29")!) == "Sun, Nov 29")
        #expect(headerDateLabel(LocalDay("2026-12-02")!) == "Wed, Dec 2")
    }

    @Test("letter dates are English month and day")
    func letterDays() {
        #expect(letterDayLabel(LocalDay("2026-11-28")!) == "Nov 28")
        #expect(letterDayLabel(LocalDay("2027-01-03")!) == "Jan 3")
    }

    @Test("day labels say today, yesterday, or the weekday and date")
    func dayLabels() {
        let today = LocalDay("2026-11-29")!
        #expect(dayLabel(today, today: today) == "Today")
        #expect(dayLabel(LocalDay("2026-11-28")!, today: today) == "Yesterday")
        #expect(dayLabel(LocalDay("2026-11-14")!, today: today) == "Saturday, November 14")
        #expect(dayLabel(LocalDay("2025-12-31")!, today: today) == "Wednesday, December 31, 2025")
    }
}

@Suite("Text limits")
struct TextLimitTests {
    @Test("one line within the limit, never half a character")
    func oneLine() {
        #expect(limitOneLine("We won\non Sunday", max: 80) == "We won on Sunday")
        #expect(limitOneLine("a\r\nb\rc", max: 80) == "a b c")
        #expect(limitOneLine("abcdef", max: 3) == "abc")
        // An emoji is two UTF-16 units: it is dropped whole rather than cut.
        #expect(limitOneLine("ab\u{1F600}", max: 3) == "ab")
        #expect(limitOneLine("ab\u{1F600}", max: 4) == "ab\u{1F600}")
    }

    @Test("trimmed or nil")
    func trimmed() {
        #expect(trimmedOrNil("  Mom ") == "Mom")
        #expect(trimmedOrNil("   ") == nil)
        #expect(trimmedOrNil(nil) == nil)
    }
}

@Suite("Timeout")
struct TimeoutTests {
    @Test("returns the result when it comes in time")
    func inTime() async throws {
        let value = try await withTimeoutOrNil(seconds: 5) { 42 }
        #expect(value == 42)
    }

    @Test("returns nil on time even when the work ignores cancellation")
    func late() async throws {
        let start = Date()
        let value: Int? = try await withTimeoutOrNil(seconds: 0.05) {
            // Ignores cancellation, like a Firestore write waiting offline.
            let deadline = Date().addingTimeInterval(1)
            while Date() < deadline { await Task.yield() }
            return 1
        }
        #expect(value == nil)
        #expect(Date().timeIntervalSince(start) < 0.9)
    }

    @Test("passes the work's error on")
    func failing() async {
        await #expect(throws: RemoteFailure(.denied)) {
            _ = try await withTimeoutOrNil(seconds: 5) { () async throws -> Int in throw RemoteFailure(.denied) }
        }
    }
}

@Suite("Brand")
struct BrandTests {
    @Test("only an explicit ON_DEVICE is on-device")
    func sources() {
        #expect(CaptionSource(wire: "ON_DEVICE") == .onDevice)
        #expect(CaptionSource(wire: "IN_CLOUD") == .inCloud)
        #expect(CaptionSource(wire: "on_device") == .inCloud)
        #expect(CaptionSource(wire: nil) == .inCloud)
        #expect(CaptionSource(wire: 1) == .inCloud)
    }

    @Test("route threads: gold here, silver a quarter towards indigo in the cloud")
    func threads() {
        #expect(CaptionSource.onDevice.threadColor.hexRGB == 0xD2A64C)
        // Soft Silver C4C5C7 taken 25% towards Deep Indigo 3E3C52 in Oklab (Compose's lerp).
        #expect(CaptionSource.inCloud.threadColor.hexRGB == 0xA0A0A8)
        #expect(AnohiniColors.warmGold.mixed(towards: AnohiniColors.deepIndigo, fraction: 0).hexRGB == 0xD2A64C)
        #expect(AnohiniColors.warmGold.mixed(towards: AnohiniColors.deepIndigo, fraction: 1).hexRGB == 0x3E3C52)
        #expect(CaptionSource.onDevice.spokenRoute == "Written on the home terminal")
        #expect(CaptionSource.inCloud.patchImageName == "patch_word_on_cloud")
    }

    @Test("quiet ink and notice felt are derived alphas of brand tokens")
    func derived() {
        #expect(FamilyInk.quiet.hexRGB == AnohiniColors.deepIndigo.hexRGB)
        #expect(FamilyInk.quiet.alpha == 0.8)
        #expect(FamilyInk.noticeFelt.hexRGB == AnohiniColors.notice.hexRGB)
        #expect(LetterType.letter.size == 19)
        #expect(LetterType.labelLarge.weight == .bold)
    }
}
