import KioskCore
import SwiftUI

/// The room's clock at the top-left (Android's `FeltClockBlock`): HH:mm embroidered in Deep
/// Indigo thread by day and in Soft Silver thread at night (the same images re-dyed, stitch
/// shading kept; the date turns Soft Silver too), one image per glyph, fixed advance,
/// `glyphHeight` tall, with the date under it, both left-aligned, and on the date's line the
/// route patch of the last note, its right edge at the stitched digits' right edge. The
/// stitched digits (not their transparent canvases) line up with the date's left edge and
/// with the top of the menu button's felt. Its size never changes.
struct FeltClockBlock: View {
    let date: Date
    let glyphHeight: CGFloat
    let route: NoteRoute

    @Environment(\.brand) private var brand

    var body: some View {
        let offset = clockDrawingOffset(glyphHeight: glyphHeight)
        VStack(alignment: .leading, spacing: 0) {
            EmbroideredTime(
                glyphs: clockGlyphs(for: date),
                text: clockText(for: date),
                glyphHeight: glyphHeight,
                night: brand.isNight
            )
            DateWithRoutePatch(
                date: roomDateText(for: date),
                color: Color(roomDateColor(night: brand.isNight)),
                route: route,
                // The date line sits right under the digits' canvases.
                digits: ClockDigits(end: clockDigitsWidth(glyphHeight: glyphHeight), bottom: -clockDigitsBottomInset(glyphHeight: glyphHeight))
            )
            .offset(x: -offset.x)
        }
        // Offsets only shift the drawing; the block's layout size stays the same.
        .offset(x: offset.x, y: offset.y)
    }
}

/// The stitched HH:mm, read as one piece of text ("Time 10:42"), not as five images.
private struct EmbroideredTime: View {
    let glyphs: [ClockGlyph]
    let text: String
    let glyphHeight: CGFloat
    let night: Bool

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(glyphs.enumerated()), id: \.offset) { _, glyph in
                GlyphImage(glyph: glyph, night: night)
                    .frame(width: glyphHeight * CGFloat(glyph.advance) / CGFloat(glyphCanvasHeight), height: glyphHeight)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Time \(text)")
    }
}

/// One embroidered glyph image, as delivered (Deep Indigo thread) or re-dyed for the night.
struct GlyphImage: View {
    let glyph: ClockGlyph
    var night = false

    var body: some View {
        if let image = night ? NightThread.image(glyph.imageName) : AndroidAsset.image(glyph.imageName) {
            Image(uiImage: image).resizable().interpolation(.medium)
        } else {
            Color.clear
        }
    }
}
