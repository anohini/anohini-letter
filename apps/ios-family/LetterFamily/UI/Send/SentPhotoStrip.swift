import FamilyCore
import SwiftUI

let removeHintText = "Long-press a photo to remove it."

/// Recently sent photos, newest first (Android `SentPhotoStrip`), each on a light felt mat
/// with the few words sent with it (small, under it). Long-press a photo to take it back
/// from the home frame (the screen asks first).
struct SentPhotoStrip: View {
    let photos: [SentPhoto]
    let onRemove: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(removeHintText)
                .letterFont(LetterType.labelMedium)
                .foregroundStyle(Palette.inkQuiet)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 10) {
                    ForEach(photos) { photo in
                        SentPhotoTile(photo: photo) { onRemove(photo.id) }
                    }
                }
                // Room for the felt mats' soft shadows.
                .padding(4)
            }
        }
    }
}

private struct SentPhotoTile: View {
    let photo: SentPhoto
    let onLongPress: () -> Void

    @Environment(\.displayScale) private var displayScale

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            FeltPatch(felt: .ivoryLight, shape: FeltShape(cornerRadius: 12), elevation: 2) {
                DecodedImage(id: photo.id, data: photo.jpeg, maxPixel: Int(72 * displayScale)) { Palette.softSilver }
                    .frame(width: 72, height: 72)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    .padding(4)
            }
            .contentShape(Rectangle())
            .onLongPressGesture(minimumDuration: 0.5, perform: onLongPress)
            .accessibilityElement()
            .accessibilityLabel("Photo sent to the home frame")
            .accessibilityAction(named: "Remove photo", onLongPress)
            if let note = photo.note {
                Text(note)
                    .letterFont(LetterType.labelSmall)
                    .foregroundStyle(Palette.inkQuiet)
                    .lineLimit(2)
            }
        }
        .frame(width: 80, alignment: .leading)
    }
}

/// Lays its children in rows, wrapping to the next row when one is full (the home chips).
struct FlowLayout: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(subviews, width: proposal.width ?? .infinity)
        let width = rows.map(\.width).max() ?? 0
        let height = rows.map(\.height).reduce(0, +) + spacing * CGFloat(max(rows.count - 1, 0))
        return CGSize(width: proposal.width ?? width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in arrange(subviews, width: bounds.width) {
            var x = bounds.minX
            for index in row.indices {
                let size = subviews[index].sizeThatFits(.unspecified)
                subviews[index].place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
                x += size.width + spacing
            }
            y += row.height + spacing
        }
    }

    private struct Row {
        var indices: [Int] = []
        var width: CGFloat = 0
        var height: CGFloat = 0
    }

    private func arrange(_ subviews: Subviews, width: CGFloat) -> [Row] {
        var rows: [Row] = []
        var row = Row()
        for index in subviews.indices {
            let size = subviews[index].sizeThatFits(.unspecified)
            let extra = row.indices.isEmpty ? size.width : row.width + spacing + size.width
            if extra > width, !row.indices.isEmpty {
                rows.append(row)
                row = Row()
            }
            row.width = row.indices.isEmpty ? size.width : row.width + spacing + size.width
            row.height = max(row.height, size.height)
            row.indices.append(index)
        }
        if !row.indices.isEmpty { rows.append(row) }
        return rows
    }
}
