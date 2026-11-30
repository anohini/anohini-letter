import FamilyCore
import SwiftUI

/*
 * The felt pieces the people screens share (boards 5, F1 and the person card): a light felt
 * pill, a gold pill that is only as wide as its words, a square paper tile in a gold running
 * stitch, and a person's round portrait in a Deep Indigo felt ring.
 */

/// The light felt pill ("Take a photo", "Draw again"); `color` for its words (red for Remove).
struct LightPillLabel: View {
    let label: String
    var color = Palette.ink
    var height: CGFloat = 52
    var style = FeltType.pill
    var busy = false

    var body: some View {
        HStack(spacing: 8) {
            if busy { ProgressView().tint(color) }
            Text(label)
                .letterFont(style)
                .foregroundStyle(color)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .padding(.horizontal, 20)
        .frame(minHeight: height)
        .felted(.ivoryLight, radius: height / 2, stitch: .quiet(inset: 3.5), shade: .patch)
    }
}

/// The gold pill at a sheet's foot ("+ Add a person", "Send and draw Ken", "Done"), as wide
/// as its words.
struct GoldPillLabel: View {
    let label: String
    var systemImage: String?
    var busy = false

    var body: some View {
        HStack(spacing: 8) {
            if busy {
                ProgressView().tint(Palette.ink)
            } else if let systemImage {
                Image(systemName: systemImage)
                    .font(.system(size: 15, weight: .bold))
                    .accessibilityHidden(true)
            }
            Text(label)
                .letterFont(FeltType.pill)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .foregroundStyle(Palette.ink)
        .padding(.horizontal, 22)
        .frame(minHeight: 52)
        .felted(.gold, radius: 26, stitch: .quiet(inset: 4.5), shade: .footButton)
    }
}

/// A square of white paper in a gold running stitch, with something inside (a photo, a
/// portrait, or the drawing's progress).
struct StitchedTile<Inside: View>: View {
    var side: CGFloat = 160
    var radius: CGFloat = 16
    @ViewBuilder let inside: Inside

    var body: some View {
        Palette.paperRaised
            .overlay { inside }
            .overlay { StitchOutline(radius: radius, stitch: Stitch(color: Palette.warmGold.opacity(0.9), inset: 3.5)) }
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
            .aspectRatio(1, contentMode: .fit)
            .frame(maxWidth: side)
    }
}

/// A person in a Deep Indigo felt ring: the portrait, or the face photo until there is one,
/// with a small spinner while the portrait is drawn on this phone.
struct PersonAvatar: View {
    let entry: PersonEntry
    var size: CGFloat = 56

    var body: some View {
        PortraitAvatar(jpeg: entry.portrait?.jpeg ?? entry.person.face, size: size - 6)
            .overlay {
                if entry.status == .drawing {
                    Circle().fill(Palette.paperRaised.opacity(0.6))
                    ProgressView().tint(Palette.ink)
                }
            }
            .padding(3)
            .background { FeltFill(felt: .indigo) }
            .clipShape(Circle())
            .shade(.patch)
            .accessibilityHidden(true)
    }
}
