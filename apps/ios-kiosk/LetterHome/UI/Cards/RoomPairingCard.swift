import KioskCore
import SwiftUI

/// The hint, one short sentence per line.
let pairingHint = "Enter it in the family app.\nNew code every 10 minutes."

/// Above the small Done pill the hint is the first sentence only, on one line.
let pairingHintShort = "Enter it in the family app."

private let pairingCorner: CGFloat = 24
private let pairingElevation: CGFloat = 8

/// The pairing prompt in the room (Android's `RoomPairingCard`), cut from the same stitched
/// felt as the words card and compact, so it fits between the clock and the wall frame: one
/// row with the hint at the end in its own width, in at most two small lines, and the code
/// at the start in the room clock's embroidered digits, as large as the rest of the row
/// allows. With `onDone` ("Show pairing code") the hint is the short sentence and Done is a
/// small felt pill under it. The small title shows above the row only when the card still
/// fits `maxHeight` with it. It scrolls inside itself only on a wall far shorter than a phone's.
struct RoomPairingCard: View {
    let code: String
    let maxHeight: CGFloat
    let onDone: TapAction?

    @Environment(\.roomFontScale) private var scale

    var body: some View {
        let withDone = onDone != nil
        let withTitle = pairingTitleFits(maxHeight: maxHeight, withDone: withDone, fontScale: scale)
        // Tighter above and below only on a wall too short for the card as it is (iPhones).
        let paddingVertical = withTitle ? pairingPaddingVertical : pairingPaddingVertical(maxHeight: maxHeight, withDone: withDone, fontScale: scale)
        FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: pairingCorner), elevation: pairingElevation, stitched: true) {
            ScrollIfNeeded(maxHeight: maxHeight) {
                VStack(alignment: .leading, spacing: pairingTitleGap) {
                    if withTitle {
                        Text(withDone ? "Pair another phone" : "Pair a family phone")
                            .roomFont(RoomType.label)
                            .foregroundStyle(Palette.feltInkMuted)
                            .lineLimit(1)
                    }
                    PairingRow(code: code, onDone: onDone)
                }
                .padding(.horizontal, pairingPaddingHorizontal)
                .padding(.vertical, paddingVertical)
            }
        }
    }
}

private struct PairingRow: View {
    let code: String
    let onDone: TapAction?

    var body: some View {
        HStack(alignment: .center, spacing: pairingRowGap) {
            // The hint is measured first at its own width; the code takes the rest.
            FittedCode(code: code, maxGlyphHeight: pairingCodeMaxGlyphHeight)
                .frame(maxWidth: .infinity, alignment: .leading)
            VStack(alignment: .trailing, spacing: pairingDoneGap) {
                Text(onDone == nil ? pairingHint : pairingHintShort)
                    .roomFont(RoomType.pairingHint)
                    .foregroundStyle(Palette.feltInkMuted)
                    .multilineTextAlignment(.trailing)
                    .lineLimit(pairingHintLines)
                if let onDone {
                    FeltPillButton(label: "Done", small: true, action: onDone)
                }
            }
            .fixedSize()
        }
    }
}
