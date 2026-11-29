import Foundation

/// Width of a pairing code digit (source pixels): a "0"'s stitched body, its advance less
/// the transparent columns at its sides. Every digit takes this width, so a code is as
/// wide whatever its digits.
public let codeDigitBodyWidth = digitAdvance - glyphLeftInset - glyphRightInset

/// Height of a pairing code digit (source pixels): the glyph canvas less `glyphCapTop`
/// above and `glyphBottomInset` below, so the code's box is the digits themselves. The top
/// row of stitches starts a few pixels above `glyphCapTop`; it is drawn, not cut.
public let codeDigitBodyHeight = glyphCanvasHeight - glyphCapTop - glyphBottomInset

/// Between two digits of a group of three (source pixels): tighter than the clock's advance.
public let codeDigitGap = 24

/// Between the code's two groups of three, where it has a space (source pixels).
public let codeGroupGap = 120

/// One digit of a pairing code and the left edge of its body, in source pixels from the
/// code's left edge.
public struct CodeDigit: Equatable, Sendable {
    public let glyph: ClockGlyph
    public let left: Int
}

/// The digits of `text` (a code as shown, "817 962") laid out in source pixels: bodies
/// `codeDigitBodyWidth` wide, `codeDigitGap` apart, `codeGroupGap` apart at a space.
/// Anything but digits and spaces is skipped.
public func codeDigits(_ text: String) -> [CodeDigit] {
    let trimmed = text.trimmingCharacters(in: .whitespaces)
    let start: (digits: [CodeDigit], gap: Int) = ([], codeDigitGap)
    return trimmed.reduce(into: start) { state, char in
        if char == " " {
            state.gap = codeGroupGap
        } else if let value = char.wholeNumberValue, char.isASCII {
            let left = state.digits.last.map { $0.left + codeDigitBodyWidth + state.gap } ?? 0
            state.digits.append(CodeDigit(glyph: digitGlyph(value), left: left))
            state.gap = codeDigitGap
        }
    }.digits
}

/// Width of the code `text` in source pixels.
public func codeSourceWidth(_ text: String) -> Int {
    codeDigits(text).last.map { $0.left + codeDigitBodyWidth } ?? 0
}

/// Width of the code `text` with glyph canvases `glyphHeight` tall (any unit, e.g. pt).
public func codeWidth(_ text: String, glyphHeight: Double) -> Double {
    glyphHeight * Double(codeSourceWidth(text)) / Double(glyphCanvasHeight)
}

/// Height of a code with glyph canvases `glyphHeight` tall: its digits' bodies.
public func codeHeight(glyphHeight: Double) -> Double {
    glyphHeight * Double(codeDigitBodyHeight) / Double(glyphCanvasHeight)
}

/// The tallest glyph canvas, at most `maxGlyphHeight`, at which the code `text` fits `width`.
public func codeGlyphHeight(_ text: String, width: Double, maxGlyphHeight: Double) -> Double {
    let sourceWidth = codeSourceWidth(text)
    return sourceWidth == 0 ? maxGlyphHeight : min(maxGlyphHeight, width * Double(glyphCanvasHeight) / Double(sourceWidth))
}

/// "Pairing code 8 1 7 9 6 2": read once, digit by digit, not as one large number.
public func pairingCodeDescription(_ text: String) -> String {
    "Pairing code " + text.filter { $0.isASCII && $0.isNumber }.map(String.init).joined(separator: " ")
}
