import KioskCore
import SwiftUI

private let cardCorner: CGFloat = 24
private let cardElevation: CGFloat = 8

/// The family's few words in Ano's room while their photo hangs on the wall (Android's
/// `RoomWordsCard`): stitched ivory felt, "From Haruto" (or "From your family") over the
/// words in at most `wordsBodyMaxLines` lines, one when the wall above the frame is short;
/// longer words end in an ellipsis. VoiceOver reads it as one piece.
struct RoomWordsCard: View {
    let message: KioskMessage
    let maxHeight: CGFloat

    @Environment(\.roomFontScale) private var scale

    var body: some View {
        let card = RoomCardMessage.family(message)
        let lines = wordsBodyLines(maxHeight: maxHeight, fontScale: scale)
        FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: cardCorner), elevation: cardElevation, stitched: true) {
            VStack(alignment: .leading, spacing: wordsLineGap) {
                Text(card.label ?? "")
                    .roomFont(RoomType.label)
                    .foregroundStyle(Palette.feltInkMuted)
                    .lineLimit(1)
                Text(card.body)
                    .roomFont(RoomType.wordsNote)
                    .foregroundStyle(Palette.feltInk)
                    .lineLimit(lines)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, wordsPaddingHorizontal)
            .padding(.vertical, wordsPaddingVertical)
        }
        .accessibilityElement(children: .combine)
    }
}
