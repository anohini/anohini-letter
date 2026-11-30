import KioskCore
import SwiftUI

/// A stored JPEG (a person's photo or portrait) decoded off the main thread, about `maxPixel`
/// on its long edge, then shown resizable in `contentMode`; nothing while it decodes or when
/// it cannot be read. Shown on this screen only; decorative for VoiceOver (the name beside it
/// says who it is).
struct JpegImage: View {
    let jpeg: Data
    let maxPixel: Int
    var contentMode: ContentMode = .fill

    @State private var image: UIImage?

    var body: some View {
        Group {
            if let image {
                Image(uiImage: image).resizable().aspectRatio(contentMode: contentMode)
            } else {
                Color.clear
            }
        }
        .accessibilityHidden(true)
        .task(id: JpegKey(jpeg: jpeg, maxPixel: maxPixel)) {
            image = await decodedJpeg(jpeg, maxPixel: maxPixel)
        }
    }
}

/// `jpeg` decoded off the main thread, at least `maxPixel` on both edges where it is that
/// large; nil when unreadable.
func decodedJpeg(_ jpeg: Data, maxPixel: Int) async -> UIImage? {
    let decoded = await Task.detached(priority: .userInitiated) {
        decodeSampled(jpeg, reqWidth: maxPixel, reqHeight: maxPixel).map(DecodedPixels.init)
    }.value
    return decoded.map { UIImage(cgImage: $0.image) }
}

/// A decoded image handed to the main actor (a `CGImage` is immutable).
private struct DecodedPixels: @unchecked Sendable {
    let image: CGImage
}

/// Decode again only when the bytes or the size change.
private struct JpegKey: Equatable {
    let jpeg: Data
    let maxPixel: Int
}

/// The People dialogs' spinner: a gold arc turning on a faint Deep Indigo ring (still for
/// Reduce Motion). Decorative: the words beside it say what runs.
struct FeltSpinner: View {
    var size: CGFloat = 44
    var lineWidth: CGFloat = 5

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        TimelineView(.animation(paused: reduceMotion)) { context in
            let turn = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1)
            ZStack {
                Circle().stroke(Palette.deepIndigo.opacity(0.15), lineWidth: lineWidth)
                Circle()
                    .trim(from: 0, to: 0.25)
                    .stroke(Palette.warmGold, style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
                    .rotationEffect(.degrees(reduceMotion ? 0 : turn * 360))
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

/// The small round picture on a person's patch: their portrait, or their photo until one
/// exists; a small spinner over it while it is drawn. Ringed in paper.
struct RoundPortrait: View {
    let entry: PersonEntry
    var size: CGFloat = 48

    @Environment(\.displayScale) private var displayScale

    var body: some View {
        ZStack {
            Palette.softSilver
            JpegImage(jpeg: entry.portrait ?? entry.face, maxPixel: Int(size * displayScale))
            if entry.status == .drawing {
                Palette.paperRaised.opacity(0.55)
                FeltSpinner(size: size * 0.46, lineWidth: 3)
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
        .overlay { Circle().stroke(Palette.paperRaised, lineWidth: 2) }
        .accessibilityHidden(true)
    }
}

/// Felt patches that wrap onto the next line when the card is narrow (Android's `FlowRow`).
struct FlowRows: Layout {
    var spacing: CGFloat = 10

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(subviews, width: proposal.width ?? .infinity)
        let height = rows.map(\.height).reduce(0, +) + spacing * CGFloat(max(rows.count - 1, 0))
        return CGSize(width: rows.map(\.width).max() ?? 0, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in arrange(subviews, width: bounds.width) {
            var x = bounds.minX
            for index in row.indices {
                let size = fittedSize(subviews[index], width: bounds.width)
                subviews[index].place(at: CGPoint(x: x, y: y + (row.height - size.height) / 2), proposal: ProposedViewSize(size))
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

    /// A patch's own size, never wider than the row (a long name wraps).
    private func fittedSize(_ subview: LayoutSubview, width: CGFloat) -> CGSize {
        let ideal = subview.sizeThatFits(.unspecified)
        guard ideal.width > width else { return ideal }
        return subview.sizeThatFits(ProposedViewSize(width: width, height: nil))
    }

    private func arrange(_ subviews: Subviews, width: CGFloat) -> [Row] {
        subviews.indices.reduce(into: [Row]()) { rows, index in
            let size = fittedSize(subviews[index], width: width)
            if let last = rows.last, !last.indices.isEmpty, last.width + spacing + size.width <= width {
                rows[rows.count - 1] = Row(indices: last.indices + [index], width: last.width + spacing + size.width, height: max(last.height, size.height))
            } else {
                rows.append(Row(indices: [index], width: size.width, height: size.height))
            }
        }
    }
}
