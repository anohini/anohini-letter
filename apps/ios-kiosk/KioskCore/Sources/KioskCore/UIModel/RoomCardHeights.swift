/// Between the clock block and the card under it (pt).
public let roomInfoGap = 16.0

/// The family's words card (pt): tighter than the room card, so two lines fit above the
/// wall frame.
public let wordsPaddingHorizontal = 20.0
public let wordsPaddingVertical = 10.0
public let wordsLineGap = 2.0

/// The words take at most this many lines (fewer when the wall is short); longer ones end
/// in an ellipsis.
public let wordsBodyMaxLines = 2

/// The compact pairing card (pt): one row of the code and, at the end, the hint with the
/// small Done pill under it.
public let pairingPaddingHorizontal = 16.0
public let pairingPaddingVertical = 16.0
public let pairingRowGap = 12.0
public let pairingTitleGap = 4.0

/// The pairing code's embroidered digits are drawn on glyph canvases at most this tall
/// (pt): the stitched digits are then about 38 pt. On a phone the row usually leaves less,
/// and the code takes what is left.
public let pairingCodeMaxGlyphHeight = 48.0

/// Between the pairing hint and the small Done pill under it (pt).
public let pairingDoneGap = 6.0

/// The pairing hint takes at most this many small lines.
public let pairingHintLines = 2

/// A felt pill is at least the 48 pt touch target, its words padded by 8 pt above and below.
public let feltPillMinHeight = 48.0
public let feltPillPaddingVertical = 8.0
public let feltPillPaddingHorizontal = 24.0

/// A small felt pill (the pairing card's Done, pt): at least 32 pt to the eye, its words
/// padded 6 pt above and below and 16 pt at the sides. Its touch target is still 48 pt.
public let feltPillSmallMinHeight = 32.0
public let feltPillSmallPaddingVertical = 6.0
public let feltPillSmallPaddingHorizontal = 16.0

/// Height (pt) of `lines` lines of room text in `fontSize` on `lineHeight` lines, at `fontScale`.
public func roomTextHeight(fontSize: Double, lineHeight: Double, lines: Int, fontScale: Double = 1) -> Double {
    (Double(lines - 1) * lineHeight + fontSize * roomFontBoxEm) * fontScale
}

/// Height (pt) of `lines` lines of `style` at `fontScale`.
public func roomTextHeight(_ style: RoomTextStyle, lines: Int = 1, fontScale: Double = 1) -> Double {
    roomTextHeight(fontSize: style.size, lineHeight: style.lineHeight, lines: lines, fontScale: fontScale)
}

/// Height (pt) of the family's words card with `bodyLines` lines of words.
public func wordsCardHeight(bodyLines: Int, fontScale: Double = 1) -> Double {
    2 * wordsPaddingVertical
        + roomTextHeight(fontSize: roomLabelSize, lineHeight: roomLabelLineHeight, lines: 1, fontScale: fontScale)
        + wordsLineGap
        + roomTextHeight(fontSize: wordsBodySize, lineHeight: wordsBodyLineHeight, lines: bodyLines, fontScale: fontScale)
}

/// How many lines of words fit in `maxHeight` (pt): `wordsBodyMaxLines`, fewer on a short
/// wall, at least one.
public func wordsBodyLines(maxHeight: Double, fontScale: Double = 1) -> Int {
    stride(from: wordsBodyMaxLines, through: 1, by: -1).first { wordsCardHeight(bodyLines: $0, fontScale: fontScale) <= maxHeight } ?? 1
}

/// Height (pt) of a small felt pill with one line of words.
public func smallFeltPillHeight(fontScale: Double = 1) -> Double {
    max(
        feltPillSmallMinHeight,
        roomTextHeight(fontSize: roomLabelSize, lineHeight: roomLabelLineHeight, lines: 1, fontScale: fontScale) + 2 * feltPillSmallPaddingVertical
    )
}

/// Height (pt) of the compact pairing card, with its small title above the row or without.
/// Without Done the row is the code beside the hint in `pairingHintLines` lines; with Done
/// (`withDone`) the hint is the short sentence on one line with the small Done pill under
/// it. The code counts at its largest (`codeHeight` of `pairingCodeMaxGlyphHeight`,
/// 39.2 pt); it is an image, so it does not grow with the font scale.
public func pairingCardHeight(withTitle: Bool, withDone: Bool, fontScale: Double = 1) -> Double {
    let code = codeHeight(glyphHeight: pairingCodeMaxGlyphHeight)
    let end = withDone
        ? roomTextHeight(fontSize: pairingHintSize, lineHeight: pairingHintLineHeight, lines: 1, fontScale: fontScale)
            + pairingDoneGap + smallFeltPillHeight(fontScale: fontScale)
        : roomTextHeight(fontSize: pairingHintSize, lineHeight: pairingHintLineHeight, lines: pairingHintLines, fontScale: fontScale)
    let title = withTitle
        ? roomTextHeight(fontSize: roomLabelSize, lineHeight: roomLabelLineHeight, lines: 1, fontScale: fontScale) + pairingTitleGap
        : 0
    return 2 * pairingPaddingVertical + title + max(code, end)
}

/// The pairing card's small title shows only when the card still fits `maxHeight` (pt) with it.
public func pairingTitleFits(maxHeight: Double, withDone: Bool, fontScale: Double = 1) -> Bool {
    pairingCardHeight(withTitle: true, withDone: withDone, fontScale: fontScale) <= maxHeight
}

/// The least padding above and below the pairing card's row (pt): the stitch, 6 pt in from
/// the felt's edge, still clears the code and the Done pill.
public let pairingPaddingVerticalMin = 8.0

/// The pairing card's padding above and below its row: `pairingPaddingVertical`, tightened
/// (down to `pairingPaddingVerticalMin`) only when even the card without its title would
/// not fit `maxHeight` (pt). iOS only: an iPhone leaves less wall above the frame than the
/// Pixel (about 74 pt on the iPhone 12 Pro, 85 pt on the iPhone 18 Pro, 99 dp on the
/// Pixel), and the card with Done needs 87.6 pt; without this its Done pill is cut off.
public func pairingPaddingVertical(maxHeight: Double, withDone: Bool, fontScale: Double = 1) -> Double {
    let deficit = pairingCardHeight(withTitle: false, withDone: withDone, fontScale: fontScale) - maxHeight
    guard deficit > 0 else { return pairingPaddingVertical }
    return max(pairingPaddingVerticalMin, pairingPaddingVertical - deficit / 2)
}
