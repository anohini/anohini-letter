import Testing
@testable import KioskCore

@Suite("RoomCardHeights")
struct RoomCardHeightsTests {

    private let delta = 0.1

    /// On the Pixel (1080 x 2410 px, 420 dpi) the date line ends about 194 dp down (measured).
    private let pixelDateBottom = 194.0

    /// The Pixel's info limit (dp): 411.4 x 918.1 dp; the 724 x 1236 clip fitted to the width
    /// and aligned to the bottom (top 215.7, height 702.4), the wall frame 177.8 clip px down
    /// (101.0 dp), less the 8 dp margin (Android `roomVideoFrame(...).infoMaxBottom`).
    private let pixelInfoMaxBottom = 308.74

    /// What is left for a card on the Pixel: from under the clock block to the info limit.
    private var pixelCardSpace: Double { pixelInfoMaxBottom - pixelDateBottom - roomInfoGap }

    @Test("the room font's box is its ascender and descender")
    func fontBox() {
        #expect(abs(roomFontBoxEm - (1_160.0 + 288.0) / 1_000.0) < 0.0001)
        #expect(abs(roomTextHeight(fontSize: 26, lineHeight: 32, lines: 1) - 37.6) < delta)
    }

    @Test("on the Pixel about 99 dp are left for a card")
    func pixelSpace() {
        #expect(abs(pixelCardSpace - 98.7) < delta)
    }

    @Test("the small felt pill is 32 pt to the eye, a little more for its words")
    func smallPill() {
        #expect(abs(smallFeltPillHeight() - 32.3) < delta)
        #expect(smallFeltPillHeight() >= feltPillSmallMinHeight)
        #expect(smallFeltPillHeight() < feltPillMinHeight)
    }

    @Test("the code counts at its largest, its stitched digits only")
    func codeAtLargest() {
        #expect(abs(codeHeight(glyphHeight: pairingCodeMaxGlyphHeight) - 39.2) < delta)
        let normal = pairingCardHeight(withTitle: false, withDone: false)
        #expect(abs(normal - pairingCardHeight(withTitle: false, withDone: false, fontScale: 0.85)) < delta)
    }

    @Test("without Done the pairing card is the code row and its padding")
    func withoutDone() {
        #expect(abs(pairingCardHeight(withTitle: false, withDone: false) - (32 + 39.2)) < delta)
        #expect(abs(pairingCardHeight(withTitle: true, withDone: false) - 95.5) < delta)
    }

    @Test("with Done the one-line hint and the small pill under it set the height")
    func withDone() {
        let end = roomTextHeight(fontSize: pairingHintSize, lineHeight: pairingHintLineHeight, lines: 1) + pairingDoneGap + smallFeltPillHeight()
        #expect(abs(end - 55.6) < delta)
        #expect(abs(pairingCardHeight(withTitle: false, withDone: true) - (32 + 55.6)) < delta)
        #expect(abs(pairingCardHeight(withTitle: true, withDone: true) - 111.9) < delta)
    }

    @Test("on a 411 pt phone the code takes what the hint leaves of the row")
    func codeTakesTheRest() {
        let row = 411.4 - 2 * 24 - 2 * pairingPaddingHorizontal - pairingRowGap
        let withDone = codeGlyphHeight("817 962", width: row - 134.9, maxGlyphHeight: pairingCodeMaxGlyphHeight)
        let withoutDone = codeGlyphHeight("817 962", width: row - 146.0, maxGlyphHeight: pairingCodeMaxGlyphHeight)
        #expect(abs(withDone - 43.9) < delta)
        #expect(abs(withoutDone - 41.3) < delta)
        #expect(codeHeight(glyphHeight: withDone) < codeHeight(glyphHeight: pairingCodeMaxGlyphHeight))
    }

    @Test("both pairing cards fit the Pixel, only the shorter one with its title")
    func fitPixel() {
        for withDone in [false, true] {
            #expect(pairingCardHeight(withTitle: false, withDone: withDone) + 10 <= pixelCardSpace)
        }
        #expect(pairingTitleFits(maxHeight: pixelCardSpace, withDone: false))
        #expect(!pairingTitleFits(maxHeight: pixelCardSpace, withDone: true))
    }

    @Test("on a taller wall the pairing card keeps its small title")
    func tallWall() {
        for withDone in [false, true] {
            #expect(pairingTitleFits(maxHeight: 120, withDone: withDone))
            #expect(pairingTitleFits(maxHeight: .infinity, withDone: withDone))
        }
    }

    @Test("larger text makes the pairing card taller")
    func largerPairing() {
        for withDone in [false, true] {
            #expect(pairingCardHeight(withTitle: false, withDone: withDone, fontScale: 1.3) > pairingCardHeight(withTitle: false, withDone: withDone))
        }
    }

    @Test("the words card fits two lines and its From line on the Pixel")
    func wordsPixel() {
        #expect(abs(wordsCardHeight(bodyLines: 2) - 88.9) < delta)
        #expect(wordsCardHeight(bodyLines: 2) <= pixelCardSpace)
        #expect(wordsBodyLines(maxHeight: pixelCardSpace) == 2)
    }

    @Test("on a shorter wall the words take one line, never more than fits")
    func wordsShort() {
        #expect(abs(wordsCardHeight(bodyLines: 1) - 66.9) < delta)
        #expect(wordsBodyLines(maxHeight: 80) == 1)
        #expect(wordsBodyLines(maxHeight: 10) == 1)
        #expect(wordsBodyLines(maxHeight: .infinity) == wordsBodyMaxLines)
    }

    @Test("larger text makes the cards taller")
    func largerWords() {
        let fixed = 2 * wordsPaddingVertical + wordsLineGap
        #expect(abs((wordsCardHeight(bodyLines: 2) - fixed) - (wordsCardHeight(bodyLines: 2, fontScale: 1.3) - fixed) / 1.3) < delta)
        #expect(wordsBodyLines(maxHeight: pixelCardSpace, fontScale: 1.3) == 1)
    }
}

@Suite("pairingPaddingVertical")
struct PairingPaddingTests {

    private let delta = 0.01

    @Test("a wall with room keeps the Android padding")
    func roomy() {
        #expect(pairingPaddingVertical(maxHeight: 98.7, withDone: true) == pairingPaddingVertical)
        #expect(pairingPaddingVertical(maxHeight: .infinity, withDone: false) == pairingPaddingVertical)
        #expect(pairingPaddingVertical(maxHeight: 71.2, withDone: false) == pairingPaddingVertical)
    }

    @Test("a short wall tightens it just enough for the card with Done to fit")
    func tightened() {
        // The iPhone 18 Pro (85 pt) and the iPhone 12 Pro (73.8 pt).
        for space in [85.0, 73.8] {
            let padding = pairingPaddingVertical(maxHeight: space, withDone: true)
            #expect(padding < pairingPaddingVertical)
            let height = pairingCardHeight(withTitle: false, withDone: true) - 2 * pairingPaddingVertical + 2 * padding
            #expect(abs(height - space) < delta)
        }
    }

    @Test("it never goes below the floor, even when the card cannot fit")
    func floor() {
        #expect(pairingPaddingVertical(maxHeight: 40, withDone: true) == pairingPaddingVerticalMin)
    }
}
