import Testing
@testable import KioskCore

@Suite("RoomLayout")
struct RoomLayoutTests {

    private let delta = 0.01

    @Test("the menu button's felt starts 19 of its 256 source pixels down")
    func buttonBody() {
        #expect(abs(feltMenuButtonBodyTop - 60.0 * 19 / 256) < delta)
    }

    @Test("the clock shares the top row with the menu button")
    func clockWidth() {
        #expect(abs(roomClockContentWidth(screenWidth: 402) - (402 - 48 - 76)) < delta)
        #expect(abs(roomClockGlyphHeight(screenWidth: 402, screenHeight: 874) - 874 * clockHeightFraction) < delta)
        #expect(abs(roomClockGlyphHeight(screenWidth: 200, screenHeight: 874) - clockGlyphHeight(screenHeight: 874, contentWidth: 200 - 124)) < delta)
    }

    @Test("the clock's drawing is shifted so its stitched digits line up with the date and the button's felt")
    func clockOffsets() {
        let offset = clockDrawingOffset(glyphHeight: 70)
        #expect(abs(offset.x - -70 * 30.0 / 480) < delta)
        #expect(abs(offset.y - (feltMenuButtonBodyTop - 70 * 48.0 / 480)) < delta)
    }

    @Test("the clock block is its glyph row and one date line tall")
    func blockHeight() {
        #expect(abs(clockBlockHeight(glyphHeight: 70) - (70 + roomTextHeight(fontSize: 26, lineHeight: 32, lines: 1))) < delta)
        #expect(clockBlockHeight(glyphHeight: 70, fontScale: 1.3) > clockBlockHeight(glyphHeight: 70))
    }

    @Test("the card under the clock gets what is left above the wall frame, never less than nothing")
    func cardSpace() {
        let space = roomInfoCardSpace(infoMaxBottom: 300, safeTop: 50, glyphHeight: 70)
        #expect(abs(space - (300 - 50 - roomOuterPadding - clockBlockHeight(glyphHeight: 70) - roomInfoGap)) < delta)
        #expect(roomInfoCardSpace(infoMaxBottom: 100, safeTop: 50, glyphHeight: 70) == 0)
    }

    @Test("the menu panel hangs from the button, overlapping its felt a little")
    func panel() {
        #expect(abs(menuPanelTop(safeTop: 59) - (59 + 24 + 60 - 6)) < delta)
        #expect(abs(menuPanelWidth(screenWidth: 402) - 402 * 0.6) < delta)
        #expect(menuPanelWidth(screenWidth: 1_000) == menuPanelMaxWidth)
        #expect(abs(menuPanelMaxHeight(screenHeight: 874, safeTop: 59) - (874 - menuPanelTop(safeTop: 59) - roomOuterPadding)) < delta)
    }
}
