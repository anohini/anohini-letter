import Foundation

/// Every embroidered glyph image is this tall (source pixels); digits share one baseline.
public let glyphCanvasHeight = 480

/// Fixed advance of every digit image (source pixels); the clock never shifts as digits change.
public let digitAdvance = 360

/// The colon's two knots sit on a narrower canvas.
public let colonAdvance = 160

/// Transparent rows above the stitched digits in every glyph image (source pixels).
public let glyphCapTop = 48

/// Transparent columns before the body of a "0" (source pixels). The clock is shifted left
/// by this much, so the stitched digits, not their canvases, line up with the date.
public let glyphLeftInset = 30

/// Transparent columns after the body of a "0" (source pixels): the same as before it. The
/// stitched digits are taken to end here whatever the last digit is, so what lines up with
/// their right edge never moves as the minutes change.
public let glyphRightInset = glyphLeftInset

/// Transparent rows below the stitched digits in every glyph image (source pixels).
public let glyphBottomInset = 40

/// The clock's glyph canvas is this share of the screen height on a phone, at the top-left
/// beside the menu button; the stitched digits themselves (cap height 384 of 480) are a
/// little smaller.
public let clockHeightFraction = 0.08

/// The whole clock never takes more than this share of the width it is given.
public let clockMaxWidthFraction = 0.9

/// One embroidered image of the room clock. Each is drawn as a whole canvas next to the
/// previous one: the transparent padding is part of the design (fixed advance), never trimmed.
public enum ClockGlyph: Int, CaseIterable, Sendable {
    case d0, d1, d2, d3, d4, d5, d6, d7, d8, d9
    case colon

    public var advance: Int { self == .colon ? colonAdvance : digitAdvance }

    public var digit: Int? { self == .colon ? nil : rawValue }

    /// The image's name in the bundle (Android's drawable-nodpi `felt_digit_*.webp`).
    public var imageName: String { digit.map { "felt_digit_\($0)" } ?? "felt_digit_colon" }
}

/// HH:mm in 24-hour time with leading zeros, as glyphs.
public func clockGlyphs(hour: Int, minute: Int) -> [ClockGlyph] {
    twoDigits(hour) + [.colon] + twoDigits(minute)
}

/// The glyphs of `date`'s local hour and minute in `calendar`'s time zone; seconds are ignored.
public func clockGlyphs(for date: Date, calendar: Calendar = .current) -> [ClockGlyph] {
    let parts = calendar.dateComponents([.hour, .minute], from: date)
    return clockGlyphs(hour: parts.hour ?? 0, minute: parts.minute ?? 0)
}

/// "10:42": what the clock says, for VoiceOver.
public func clockText(for date: Date, calendar: Calendar = .current) -> String {
    clockGlyphs(for: date, calendar: calendar).map { $0.digit.map(String.init) ?? ":" }.joined()
}

/// The glyph of one decimal `digit` (0 to 9).
public func digitGlyph(_ digit: Int) -> ClockGlyph {
    ClockGlyph(rawValue: min(max(digit, 0), 9)) ?? .d0
}

private func twoDigits(_ value: Int) -> [ClockGlyph] {
    [digitGlyph(value / 10 % 10), digitGlyph(value % 10)]
}

/// Total advance of `glyphs` in source pixels.
public func clockAdvance(_ glyphs: [ClockGlyph]) -> Int {
    glyphs.reduce(0) { $0 + $1.advance }
}

/// Width of an HH:mm clock in source pixels (four digits and the colon).
private let hhmmAdvance = 4 * digitAdvance + colonAdvance

/// Height of the glyph canvases (any unit, e.g. pt): `clockHeightFraction` of
/// `screenHeight`, reduced when the clock would be wider than `clockMaxWidthFraction` of
/// `contentWidth` (the width beside the menu button).
public func clockGlyphHeight(screenHeight: Double, contentWidth: Double) -> Double {
    let byHeight = screenHeight * clockHeightFraction
    let byWidth = contentWidth * clockMaxWidthFraction * Double(glyphCanvasHeight) / Double(hhmmAdvance)
    return min(byHeight, byWidth)
}

/// Width of the stitched digits of an HH:mm clock with glyph canvases `glyphHeight` tall,
/// from the left edge of the first digit's body (where the date starts) to the right edge
/// of the last one's.
public func clockDigitsWidth(glyphHeight: Double) -> Double {
    glyphHeight * Double(hhmmAdvance - glyphLeftInset - glyphRightInset) / Double(glyphCanvasHeight)
}

/// How far above the bottom of glyph canvases `glyphHeight` tall the stitched digits end.
public func clockDigitsBottomInset(glyphHeight: Double) -> Double {
    glyphHeight * Double(glyphBottomInset) / Double(glyphCanvasHeight)
}

/// Short weekday and month, as on the stitched-clock design: "Thu, Nov 20" (English).
public func roomDateText(for date: Date, timeZone: TimeZone = .current) -> String {
    let style = Date.VerbatimFormatStyle(
        format: "\(weekday: .abbreviated), \(month: .abbreviated) \(day: .defaultDigits)",
        locale: Locale(identifier: "en_US_POSIX"),
        timeZone: timeZone,
        calendar: Calendar(identifier: .gregorian)
    )
    return date.formatted(style)
}
