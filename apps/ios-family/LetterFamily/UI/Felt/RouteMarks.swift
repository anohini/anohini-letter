import FamilyCore
import SwiftUI

/// The embroidered route patch (a merrowed name tape): gold "ON DEVICE" or silver "ON CLOUD",
/// `width` wide at the art's 640 x 220 aspect, with a soft drop shadow under the badge only.
/// The family app shows one on every letter (72 pt). VoiceOver: where it was written.
struct RoutePatch: View {
    let source: CaptionSource
    var width: CGFloat = CGFloat(notePatchWidth)

    var body: some View {
        Group {
            if let image = AndroidAsset.image(source.patchImageName) {
                Image(uiImage: image)
                    .resizable()
                    .interpolation(.medium)
                    .feltShadow(elevation: CGFloat(routePatchElevation(width: Double(width))))
            } else {
                Capsule().fill(Palette.thread(source))
            }
        }
        .frame(width: width, height: width * CGFloat(patchSourceHeight / patchSourceWidth))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(source.spokenRoute)
    }
}

/// A tiny dot in the route's thread, ringed in a faint ink so it shows on the felt
/// (Android `RouteDot`). VoiceOver names the route.
struct RouteDot: View {
    let source: CaptionSource

    var body: some View {
        Circle()
            .fill(Palette.thread(source))
            .overlay { Circle().strokeBorder(Palette.deepIndigo.opacity(0.35), lineWidth: 1) }
            .frame(width: 12, height: 12)
            .accessibilityElement()
            .accessibilityLabel(source.spokenRoute)
    }
}

/// The morning sun, sewn in Warm Gold: a disc with eight short rays. Decorative.
struct SunMark: View {
    var size: CGFloat = 20

    var body: some View {
        Canvas { context, canvas in
            let center = CGPoint(x: canvas.width / 2, y: canvas.height / 2)
            let disc = min(canvas.width, canvas.height) * 0.22
            context.fill(Path(ellipseIn: CGRect(x: center.x - disc, y: center.y - disc, width: 2 * disc, height: 2 * disc)), with: .color(Palette.warmGold))
            var rays = Path()
            for ray in 0..<8 {
                let angle = 2 * Double.pi * Double(ray) / 8
                let direction = CGPoint(x: cos(angle), y: sin(angle))
                rays.move(to: CGPoint(x: center.x + direction.x * disc * 1.6, y: center.y + direction.y * disc * 1.6))
                rays.addLine(to: CGPoint(x: center.x + direction.x * disc * 2.2, y: center.y + direction.y * disc * 2.2))
            }
            context.stroke(rays, with: .color(Palette.warmGold), style: StrokeStyle(lineWidth: 1.6, lineCap: .round))
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

/// This morning: a small felt tag with the sun and the time she was up ("6:40"); VoiceOver
/// hears "Up at 6:40 this morning" (Android `MorningTag`).
struct MorningTag: View {
    let upAtLabel: String
    var compact = false

    var body: some View {
        FeltPatch(felt: .ivoryLight, shape: FeltShape(cornerRadius: compact ? 14 : 18), elevation: 2) {
            HStack(spacing: compact ? 6 : 8) {
                SunMark(size: compact ? 16 : 20)
                Text(upAtLabel)
                    .letterFont(compact ? LetterType.titleSmall : LetterType.titleMedium)
                    .foregroundStyle(Palette.ink)
            }
            .padding(.horizontal, compact ? 10 : 14)
            .padding(.vertical, compact ? 5 : 8)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(morningDescription(upAtLabel))
    }
}

/// A home's label as a small felt name tag, stitched in gold (the overview's cards, the top
/// of a home's TODAY and its fold).
struct HomeNamePatch: View {
    let label: String

    var body: some View {
        FeltPatch(felt: .ivoryLight, shape: FeltShape(cornerRadius: 14), elevation: 2, stitched: true) {
            Text(label)
                .letterFont(LetterType.titleSmall)
                .foregroundStyle(Palette.ink)
                .lineLimit(1)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
        }
    }
}
