import FamilyCore
import SwiftUI

/// What VoiceOver says for the silver patch on Ano's pictures (Android `PICTURE_CLOUD_LABEL`).
let pictureCloudLabel = "Drawn in the cloud"

/// The patch on a picture: a little smaller than a letter's, so it reads as the picture's own.
let picturePatchWidth: CGFloat = 64

/// The silver "ON CLOUD" patch: every picture of Ano's is drawn in the cloud.
struct CloudPicturePatch: View {
    var width: CGFloat = picturePatchWidth

    var body: some View {
        RoutePatch(source: .inCloud, width: width)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(pictureCloudLabel)
    }
}

/// A stored JPEG decoded off the main thread at most `maxPixel` on the long edge, then shown
/// resizable; nothing while it decodes or when it cannot be read. Keyed by the bytes, not
/// the core app's `DecodedImages` IDs: two homes can each have a picture of the same day.
struct PictureImage: View {
    let jpeg: Data
    let maxPixel: Int
    var contentMode: ContentMode = .fit

    @State private var image: UIImage?

    var body: some View {
        Group {
            if let image {
                Image(uiImage: image).resizable().aspectRatio(contentMode: contentMode)
            } else {
                Color.clear
            }
        }
        .task(id: PictureKey(jpeg: jpeg, maxPixel: maxPixel)) {
            image = await decodedPicture(jpeg, maxPixel: maxPixel)
        }
    }
}

/// `jpeg` decoded off the main thread at most `maxPixel` on the long edge; nil when unreadable.
func decodedPicture(_ jpeg: Data, maxPixel: Int) async -> UIImage? {
    let decoded = await Task.detached(priority: .userInitiated) {
        downsampledImage(jpeg, maxPixel: maxPixel).map(PicturePixels.init)
    }.value
    return decoded.map { UIImage(cgImage: $0.cgImage) }
}

/// A decoded image handed from the decoding task to the main actor (a `CGImage` is immutable).
private struct PicturePixels: @unchecked Sendable {
    let cgImage: CGImage
}

/// Redecode only when the bytes or the size change.
private struct PictureKey: Equatable {
    let jpeg: Data
    let maxPixel: Int
}

/// Pills that wrap onto the next line when the card is narrow (Android `FlowRow`).
struct PillFlowLayout: Layout {
    var spacing: CGFloat = 12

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
                let size = subviews[index].sizeThatFits(.unspecified)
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

    private func arrange(_ subviews: Subviews, width: CGFloat) -> [Row] {
        subviews.indices.reduce(into: [Row]()) { rows, index in
            let size = subviews[index].sizeThatFits(.unspecified)
            let last = rows.last
            let fits = last.map { !$0.indices.isEmpty && $0.width + spacing + size.width <= width } ?? false
            if fits, let row = last {
                rows[rows.count - 1] = Row(indices: row.indices + [index], width: row.width + spacing + size.width, height: max(row.height, size.height))
            } else {
                rows.append(Row(indices: [index], width: size.width, height: size.height))
            }
        }
    }
}
