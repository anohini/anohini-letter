import SwiftUI

/// `content` as it is when it fits `maxHeight`, else scrolling inside that height (the felt
/// around it keeps its shadow; only what is inside scrolls). Only as tall as its content.
struct ScrollIfNeeded<Content: View>: View {
    let maxHeight: CGFloat
    @ViewBuilder let content: Content

    var body: some View {
        CappedHeight(maxHeight: maxHeight) {
            ViewThatFits(in: .vertical) {
                content
                ScrollView(.vertical) { content }
                    .scrollBounceBehavior(.basedOnSize)
            }
        }
    }
}

/// Proposes at most `maxHeight` to its one subview and takes the subview's own size (a
/// `frame(maxHeight:)` would grow to whatever height it is offered).
private struct CappedHeight: Layout {
    let maxHeight: CGFloat

    private func capped(_ proposal: ProposedViewSize) -> ProposedViewSize {
        ProposedViewSize(width: proposal.width, height: min(proposal.height ?? maxHeight, maxHeight))
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let child = subviews.first else { return .zero }
        let size = child.sizeThatFits(capped(proposal))
        return CGSize(width: size.width, height: min(size.height, maxHeight))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, anchor: .topLeading, proposal: ProposedViewSize(bounds.size))
    }
}
