import KioskCore
import SwiftUI

/// The pairing `code` ("817 962") in the room clock's embroidered digits, tighter than the
/// clock (`codeDigits`): each digit takes its stitched body only. Its box is the digits
/// themselves; laid out by `FittedCode`, it fills the size it is given. Each digit's whole
/// canvas is drawn over its body, not clipped, so no stitch is cut where it reaches a
/// little past the body; the canvases overlap only where transparent. The thread stays
/// Deep Indigo day and night (it sits on ivory felt). Read once, digit by digit.
struct EmbroideredCode: View {
    let code: String

    var body: some View {
        GeometryReader { geometry in
            let scale = geometry.size.height / CGFloat(codeDigitBodyHeight)
            ZStack(alignment: .topLeading) {
                ForEach(Array(codeDigits(code).enumerated()), id: \.offset) { _, digit in
                    GlyphImage(glyph: digit.glyph)
                        .frame(width: CGFloat(digitAdvance) * scale, height: CGFloat(glyphCanvasHeight) * scale)
                        .offset(x: CGFloat(digit.left - glyphLeftInset) * scale, y: -CGFloat(glyphCapTop) * scale)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(pairingCodeDescription(code))
    }
}

/// The code as large as the width it is offered allows, up to `maxGlyphHeight` canvases
/// (`codeGlyphHeight`); a new code cross-fades in, the box keeps its size.
struct FittedCode: View {
    let code: String
    let maxGlyphHeight: CGFloat

    var body: some View {
        CodeFitLayout(code: code, maxGlyphHeight: maxGlyphHeight) {
            ZStack {
                EmbroideredCode(code: code)
                    .id(code)
                    .transition(.opacity)
            }
            .animation(.easeInOut(duration: 0.3), value: code)
        }
    }
}

private struct CodeFitLayout: Layout {
    let code: String
    let maxGlyphHeight: CGFloat

    private func size(forWidth width: CGFloat?) -> CGSize {
        let glyphHeight = codeGlyphHeight(code, width: width ?? .infinity, maxGlyphHeight: maxGlyphHeight)
        return CGSize(width: codeWidth(code, glyphHeight: glyphHeight), height: codeHeight(glyphHeight: glyphHeight))
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        size(forWidth: proposal.width)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let fitted = size(forWidth: bounds.width)
        let origin = CGPoint(x: bounds.minX, y: bounds.midY - fitted.height / 2)
        subviews.first?.place(at: origin, anchor: .topLeading, proposal: ProposedViewSize(fitted))
    }
}
