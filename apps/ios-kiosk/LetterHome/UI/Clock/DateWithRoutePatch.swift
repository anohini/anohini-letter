import KioskCore
import SwiftUI

/// The date, and beside it the route badge of the last note where `datePatchPlacement` puts
/// it: centred on the middle of the date's capitals (its first baseline less half the
/// font's cap height), ending at the stitched `digits`' right edge and clear of them. The
/// line keeps the date's size (the badge may reach a little above it), and the badge's slot
/// is laid out even before the first note, so nothing moves when it appears.
struct DateWithRoutePatch: View {
    let date: String
    let color: Color
    let route: NoteRoute
    let digits: ClockDigits

    @Environment(\.roomFontScale) private var scale

    var body: some View {
        DatePatchLayout(
            digits: digits,
            lineHeight: RoomType.date.lineHeight * scale,
            capHeight: RoomType.date.size * scale * roomFontCapHeightEm
        ) {
            Text(date)
                .roomFont(RoomType.date)
                .foregroundStyle(color)
                .lineLimit(1)
                .fixedSize()
            LastNoteRoutePatch(route: route)
        }
    }
}

/// Places the date at the start and the badge's slot (the second subview) beside it.
private struct DatePatchLayout: Layout {
    let digits: ClockDigits
    let lineHeight: CGFloat
    let capHeight: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let text = subviews.first else { return .zero }
        let size = text.sizeThatFits(.unspecified)
        let patch = placement(text: text, size: size)
        let width = max(size.width, patch.start + patch.width)
        return CGSize(width: min(width, proposal.width ?? width), height: size.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let text = subviews.first else { return }
        let size = text.sizeThatFits(.unspecified)
        text.place(at: bounds.origin, anchor: .topLeading, proposal: ProposedViewSize(size))
        guard subviews.count > 1 else { return }
        let patch = placement(text: text, size: size)
        subviews[1].place(
            at: CGPoint(x: bounds.minX + patch.start, y: bounds.minY + patch.top),
            anchor: .topLeading,
            proposal: ProposedViewSize(width: patch.width, height: patch.height)
        )
    }

    private func placement(text: LayoutSubview, size: CGSize) -> DatePatchPlacement {
        let baseline = text.dimensions(in: ProposedViewSize(size))[VerticalAlignment.firstTextBaseline]
        let metrics = DateLineMetrics(width: size.width, lineHeight: min(size.height, lineHeight), baseline: baseline, capHeight: capHeight)
        return datePatchPlacement(date: metrics, digits: digits)
    }
}

/// Beside the room's date: the patch of the side that wrote the last note of this session,
/// so it reads as the current mode and is always true; nothing before the first note. It
/// fills the slot its parent sizes; a change cross-fades. It dims with the room at night.
struct LastNoteRoutePatch: View {
    let route: NoteRoute

    @Environment(\.brand) private var brand

    var body: some View {
        ZStack {
            RoutePatch(route: route, dimmed: brand.isNight)
                .id(route)
                .transition(.opacity)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .animation(.easeInOut(duration: 0.3), value: route)
    }
}

/// The badge's drop shadow at `datePatchWidth` wide (Android dp); it scales with the badge.
private let badgeElevation: CGFloat = 3

/// The embroidered badge (a merrowed name tape) for a note Ano wrote: gold "On device" or
/// silver "On cloud", level, filling the size it is given at the images' aspect. Nothing
/// for `.none`. It casts a soft drop shadow under the badge only (the images' alpha), and
/// `dimmed` lays the room's night veil over the badge's own stitches, never over its shadow.
struct RoutePatch: View {
    let route: NoteRoute
    var dimmed = false

    var body: some View {
        if let name = route.patchImageName, let image = AndroidAsset.image(name) {
            GeometryReader { geometry in
                let badge = Image(uiImage: image).resizable().interpolation(.medium)
                badge
                    .overlay {
                        if dimmed {
                            Palette.nightVeil.mask(badge)
                        }
                    }
                    .feltShadow(elevation: badgeElevation * geometry.size.width / datePatchWidth)
            }
            .aspectRatio(patchSourceWidth / patchSourceHeight, contentMode: .fit)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(routeWordDescription(route) ?? "")
        }
    }
}
