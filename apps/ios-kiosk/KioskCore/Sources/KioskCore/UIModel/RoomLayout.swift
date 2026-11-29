/// Outer margin of Ano's room screen (pt).
public let roomOuterPadding = 24.0

/// The pairing card and the family's words keep a readable width on a wide screen (pt).
public let roomCardMaxWidth = 480.0

/// Between the clock and the menu button (pt).
public let clockButtonGap = 16.0

/// The felt menu button's image and touch target (pt); the felt body is 218 of its 256
/// source pixels and starts `feltMenuButtonBodyTop` below the target's top.
public let feltMenuButtonSize = 60.0
public let feltMenuButtonBodyTop = feltMenuButtonSize * 19 / 256

/// The felt body's share of the button image (218 of 256 source pixels).
public let feltMenuButtonBodyShare = 218.0 / 256.0

/// The menu panel overlaps the bottom of the menu button's felt a little, as if it hangs from it.
public let menuPanelOverlap = 6.0
public let menuPanelWidthFraction = 0.6
public let menuPanelMaxWidth = 420.0
public let menuPanelMillis = 200
public let menuPanelStartScale = 0.8

/// The width the clock may take: the screen less its margins, the menu button and the gap.
public func roomClockContentWidth(screenWidth: Double) -> Double {
    screenWidth - 2 * roomOuterPadding - (feltMenuButtonSize + clockButtonGap)
}

/// The room clock's glyph canvas height on a screen `screenWidth` x `screenHeight` (pt).
public func roomClockGlyphHeight(screenWidth: Double, screenHeight: Double) -> Double {
    clockGlyphHeight(screenHeight: screenHeight, contentWidth: roomClockContentWidth(screenWidth: screenWidth))
}

/// How far the clock block's drawing is shifted from its layout place: left by the glyphs'
/// left inset (so the stitched digits, not their canvases, start at the margin, as the
/// date does) and down so the stitched digits' top meets the top of the menu button's felt.
public func clockDrawingOffset(glyphHeight: Double) -> (x: Double, y: Double) {
    let scale = glyphHeight / Double(glyphCanvasHeight)
    return (x: -Double(glyphLeftInset) * scale, y: feltMenuButtonBodyTop - Double(glyphCapTop) * scale)
}

/// The clock block's layout height: the glyph canvases and one date line.
public func clockBlockHeight(glyphHeight: Double, fontScale: Double = 1) -> Double {
    glyphHeight + roomTextHeight(RoomType.date, fontScale: fontScale)
}

/// What is left for the card under the clock (pt): from under the clock block and its gap
/// down to `infoMaxBottom` (from the screen's top; the room's limit above the wall frame).
public func roomInfoCardSpace(infoMaxBottom: Double, safeTop: Double, glyphHeight: Double, fontScale: Double = 1) -> Double {
    max(0, infoMaxBottom - safeTop - roomOuterPadding - clockBlockHeight(glyphHeight: glyphHeight, fontScale: fontScale) - roomInfoGap)
}

/// The menu panel's top (from the screen's top): under the button, overlapping its felt.
public func menuPanelTop(safeTop: Double) -> Double {
    safeTop + roomOuterPadding + feltMenuButtonSize - menuPanelOverlap
}

/// The menu panel's width: a share of the screen, at most `menuPanelMaxWidth`.
public func menuPanelWidth(screenWidth: Double) -> Double {
    min(screenWidth * menuPanelWidthFraction, menuPanelMaxWidth)
}

/// The tallest the menu panel may be before it scrolls.
public func menuPanelMaxHeight(screenHeight: Double, safeTop: Double) -> Double {
    max(0, screenHeight - menuPanelTop(safeTop: safeTop) - roomOuterPadding)
}
