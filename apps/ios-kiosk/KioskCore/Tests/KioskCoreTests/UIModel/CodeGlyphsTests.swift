import Testing
@testable import KioskCore

@Suite("CodeGlyphs")
struct CodeGlyphsTests {

    private let delta = 0.01

    @Test("a code digit is a zero's stitched body")
    func body() {
        #expect(codeDigitBodyWidth == 300)
        #expect(codeDigitBodyHeight == 392)
    }

    @Test("digits sit 24 px apart, the two groups 120 px apart")
    func layout() {
        let digits = codeDigits("817 962")
        #expect(digits.map(\.glyph) == [.d8, .d1, .d7, .d9, .d6, .d2])
        #expect(digits.map(\.left) == [0, 324, 648, 1_068, 1_392, 1_716])
        #expect(codeSourceWidth("817 962") == 6 * 300 + 4 * 24 + 120)
    }

    @Test("every code is as wide, whatever its digits")
    func sameWidth() {
        #expect(codeSourceWidth("111 111") == codeSourceWidth("888 888"))
    }

    @Test("anything but digits and the group space is skipped")
    func skipped() {
        #expect(codeDigits("817 962") == codeDigits(" 817-x 962 "))
        #expect(codeDigits("").isEmpty)
        #expect(codeSourceWidth("") == 0)
    }

    @Test("the code's box scales with the glyph canvas")
    func box() {
        #expect(abs(codeWidth("817 962", glyphHeight: 480) - 2_016) < delta)
        #expect(abs(codeHeight(glyphHeight: 480) - 392) < delta)
        #expect(abs(codeWidth("817 962", glyphHeight: 48) - 201.6) < delta)
        #expect(abs(codeHeight(glyphHeight: 48) - 39.2) < delta)
    }

    @Test("the code takes the largest canvas that fits its width, up to the cap")
    func fit() {
        #expect(abs(codeGlyphHeight("817 962", width: 400, maxGlyphHeight: 48) - 48) < delta)
        let height = codeGlyphHeight("817 962", width: 184.5, maxGlyphHeight: 48)
        #expect(abs(height - 184.5 * 480 / 2_016) < delta)
        #expect(abs(codeWidth("817 962", glyphHeight: height) - 184.5) < delta)
    }

    @Test("an empty code takes the cap")
    func empty() {
        #expect(codeGlyphHeight("", width: 100, maxGlyphHeight: 48) == 48)
    }

    @Test("the code is read once, digit by digit")
    func description() {
        #expect(pairingCodeDescription("817 962") == "Pairing code 8 1 7 9 6 2")
    }
}
