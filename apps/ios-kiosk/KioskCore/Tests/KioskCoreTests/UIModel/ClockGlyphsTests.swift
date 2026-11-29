import Foundation
import Testing
@testable import KioskCore

@Suite("ClockGlyphs")
struct ClockGlyphsTests {

    @Test("the time becomes HH colon mm glyphs")
    func hhmm() {
        #expect(clockGlyphs(hour: 10, minute: 42) == [.d1, .d0, .colon, .d4, .d2])
    }

    @Test("hours and minutes keep their leading zero")
    func leadingZero() {
        #expect(clockGlyphs(hour: 8, minute: 5) == [.d0, .d8, .colon, .d0, .d5])
    }

    @Test("midnight and the last minute of the day use 24 hour time")
    func twentyFourHours() {
        #expect(clockGlyphs(hour: 0, minute: 0) == [.d0, .d0, .colon, .d0, .d0])
        #expect(clockGlyphs(hour: 23, minute: 59) == [.d2, .d3, .colon, .d5, .d9])
    }

    @Test("a date gives the glyphs of its local hour and minute; seconds do not change them")
    func fromDate() throws {
        let zone = try #require(TimeZone(identifier: "Asia/Tokyo"))
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        let date = try #require(calendar.date(from: DateComponents(year: 2026, month: 11, day: 20, hour: 10, minute: 42, second: 59)))
        #expect(clockGlyphs(for: date, calendar: calendar) == clockGlyphs(hour: 10, minute: 42))
        #expect(clockText(for: date, calendar: calendar) == "10:42")
    }

    @Test("digits have a fixed advance and the colon is narrower")
    func advances() {
        let digits = ClockGlyph.allCases.filter { $0 != .colon }
        #expect(Set(digits.map(\.advance)) == [digitAdvance])
        #expect(ClockGlyph.colon.advance < digitAdvance)
        #expect(clockAdvance(clockGlyphs(hour: 12, minute: 34)) == 4 * digitAdvance + ClockGlyph.colon.advance)
    }

    @Test("glyph digits map to their numeral and back")
    func digits() {
        #expect(ClockGlyph.allCases.filter { $0 != .colon }.map(\.digit) == Array(0...9))
        #expect((0...9).map { digitGlyph($0).digit } == Array(0...9))
        #expect(ClockGlyph.colon.digit == nil)
    }

    @Test("each glyph names its embroidered image")
    func imageNames() {
        #expect(ClockGlyph.d0.imageName == "felt_digit_0")
        #expect(ClockGlyph.d9.imageName == "felt_digit_9")
        #expect(ClockGlyph.colon.imageName == "felt_digit_colon")
    }

    @Test("on a phone the clock height follows the screen height")
    func byHeight() {
        #expect(abs(clockGlyphHeight(screenHeight: 900, contentWidth: 400) - 900 * clockHeightFraction) < 0.01)
    }

    @Test("a narrow screen limits the clock by its width")
    func byWidth() {
        let height = clockGlyphHeight(screenHeight: 918, contentWidth: 200)
        let width = height * Double(clockAdvance(clockGlyphs(hour: 12, minute: 0))) / Double(glyphCanvasHeight)
        #expect(abs(width - 200 * clockMaxWidthFraction) < 0.01)
    }

    @Test("the stitched digits end where the last digit's body ends, whatever the time")
    func digitsWidth() {
        let canvas = Double(glyphCanvasHeight)
        let body = Double(1_600 - glyphLeftInset - glyphRightInset)
        #expect(abs(clockDigitsWidth(glyphHeight: canvas) - body) < 0.01)
        #expect(abs(clockDigitsWidth(glyphHeight: canvas / 4) - body / 4) < 0.01)
    }

    @Test("the stitched digits stop a little above the bottom of their canvases")
    func bottomInset() {
        let canvas = Double(glyphCanvasHeight)
        #expect(abs(clockDigitsBottomInset(glyphHeight: canvas) - Double(glyphBottomInset)) < 0.01)
        #expect(abs(clockDigitsBottomInset(glyphHeight: canvas / 4) - Double(glyphBottomInset) / 4) < 0.01)
    }

    @Test("the date under the clock is short weekday and month, in English")
    func dateText() throws {
        let zone = try #require(TimeZone(identifier: "Asia/Tokyo"))
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        let date = try #require(calendar.date(from: DateComponents(year: 2026, month: 11, day: 20, hour: 23, minute: 30)))
        #expect(roomDateText(for: date, timeZone: zone) == "Fri, Nov 20")
        #expect(roomDateText(for: date, timeZone: try #require(TimeZone(identifier: "UTC"))) == "Fri, Nov 20")
        let newYear = try #require(calendar.date(from: DateComponents(year: 2027, month: 1, day: 3, hour: 9)))
        #expect(roomDateText(for: newYear, timeZone: zone) == "Sun, Jan 3")
    }
}
