import Testing
@testable import KioskCore

@Suite("datePatchPlacement")
struct DatePatchTests {

    private let delta = 0.01

    /// "Tue, Nov 24" at font scale 1 (pt): 26 pt letters on a 32 pt line, the baseline 25 pt down.
    private func date(width: Double = 150, lineHeight: Double = 32, baseline: Double = 25) -> DateLineMetrics {
        DateLineMetrics(width: width, lineHeight: lineHeight, baseline: baseline, capHeight: 26 * roomFontCapHeightEm)
    }

    /// The stitched digits end 300 pt from the date's start, 7 pt above the date line.
    private let digits = ClockDigits(end: 300, bottom: -7)

    private func badgeMiddle(_ patch: DatePatchPlacement) -> Double { (patch.badgeTop + patch.badgeBottom) / 2 }

    @Test("the date's optical middle is half way up its capitals")
    func opticalCentre() {
        #expect(abs(date().opticalCentre - (25 - 26 * 0.7 / 2)) < delta)
    }

    @Test("with room it is about 104 wide, ends at the digits' right edge and centres on the capitals")
    func roomy() {
        let patch = datePatchPlacement(date: date(), digits: digits)
        #expect(abs(patch.width - datePatchWidth) < delta)
        #expect(abs(patch.start - (300 - datePatchWidth)) < delta)
        #expect(abs(patch.height - datePatchWidth * patchSourceHeight / patchSourceWidth) < delta)
        #expect(abs(badgeMiddle(patch) - date().opticalCentre) < delta)
    }

    /// Measured on the Pixel (1080 px wide, 420 dpi): the caps of "Tue" run from y = 452 to
    /// the baseline at y = 498 (middle 475); the date line's box starts at y = 418.
    @Test("on the Pixel the badge's middle meets the middle of the date's capitals within 1 pt")
    func pixel() {
        let density = 420.0 / 160.0
        let lineTop = 418.0
        let capsMiddle = ((452.0 + 498.0) / 2 - lineTop) / density
        let pixelDate = date(width: 140, baseline: (498 - lineTop) / density)
        let patch = datePatchPlacement(date: pixelDate, digits: ClockDigits(end: 236.8, bottom: -6.15))
        #expect(abs(badgeMiddle(patch) - capsMiddle) <= 1)
        #expect(patch.badgeTop >= -6.15 + datePatchClockGap)
    }

    @Test("the cap height is Zen Maru Gothic's (OS/2 sCapHeight 700 of 1000 units)")
    func capHeight() {
        #expect(roomFontCapHeightEm == 0.7)
    }

    @Test("the visible badge, not its canvas, is what centres")
    func visibleBadge() {
        let patch = datePatchPlacement(date: date(), digits: digits)
        let scale = patch.width / patchSourceWidth
        #expect(abs(patch.badgeTop - (patch.top + badgeTop * scale)) < delta)
        #expect(abs(patch.badgeBottom - (patch.top + badgeBottom * scale)) < delta)
    }

    @Test("it is never taller than one and a half date lines")
    func maxLines() {
        let patch = datePatchPlacement(date: date(lineHeight: 20, baseline: 16), digits: ClockDigits(end: 300, bottom: -40))
        #expect(abs(patch.height - 30) < delta)
        #expect(abs(patch.start + patch.width - 300) < delta)
    }

    @Test("it shrinks to stay clear of the clock digits above")
    func clearOfDigits() {
        let near = ClockDigits(end: 300, bottom: 0)
        let patch = datePatchPlacement(date: date(), digits: near)
        #expect(patch.width < datePatchWidth)
        #expect(abs(patch.badgeTop - (near.bottom + datePatchClockGap)) < delta)
        #expect(abs(badgeMiddle(patch) - date().opticalCentre) < delta)
        #expect(abs(patch.start + patch.width - 300) < delta)
    }

    @Test("even below the old size it never touches the digits")
    func crowded() {
        let crowded = ClockDigits(end: 300, bottom: 8)
        let patch = datePatchPlacement(date: date(), digits: crowded)
        #expect(patch.width < datePatchMinWidth)
        #expect(patch.badgeTop >= crowded.bottom + datePatchClockGap - delta)
    }

    @Test("a long date shrinks it to fit, keeping the gap")
    func longDate() {
        let patch = datePatchPlacement(date: date(width: 200), digits: digits)
        #expect(abs(patch.width - (300 - 200 - datePatchGap)) < delta)
        #expect(abs(patch.start - (200 + datePatchGap)) < delta)
    }

    @Test("below the old 62 it stops shrinking and follows the date instead")
    func followsDate() {
        let patch = datePatchPlacement(date: date(width: 240), digits: digits)
        #expect(abs(patch.width - datePatchMinWidth) < delta)
        #expect(abs(patch.start - (240 + datePatchGap)) < delta)
        #expect(abs(badgeMiddle(patch) - date().opticalCentre) < delta)
    }

    @Test("it never overlaps the date")
    func neverOverlaps() {
        for width in stride(from: 0.0, through: 400, by: 10) {
            let patch = datePatchPlacement(date: date(width: width), digits: digits)
            #expect(patch.start >= width + datePatchGap - delta, "date \(width)")
        }
    }
}
