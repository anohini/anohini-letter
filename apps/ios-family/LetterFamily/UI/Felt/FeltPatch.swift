import FamilyCore
import SwiftUI

/// The felt the family app is cut from (the kiosk room's felt).
enum Felt: Hashable {
    /// Warm ivory flocked felt: cards, chips.
    case ivory
    /// The same felt lifted towards raised paper: pills, the letter paper, tags.
    case ivoryLight
    /// Deep Indigo felt: name patches, the frame around a photo, the code boxes.
    case indigo
    /// Warm Gold dyed into the ivory felt: the sun tag and the main buttons.
    case gold
    /// The Notice red dyed into the ivory felt: a notice strip only.
    case notice
}

/// Felt cut to a rounded rectangle.
struct FeltShape: Equatable {
    let cornerRadius: CGFloat

    var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: cornerRadius, style: .circular)
    }
}

/// The running stitch: short round-capped dashes 6 pt inside the felt's edge.
private let stitchInset: CGFloat = 6
let stitchStyle = StrokeStyle(lineWidth: 1.6, lineCap: .round, dash: [5, 5])

/// A felt button pressed in: its shadow shrinks to this share and it scales down a touch.
private let feltPressedElevationShare: CGFloat = 0.25
private let feltPressedScale: CGFloat = 0.98

/// A raised felt patch (Android's `FeltPatch`): a soft Deep Indigo drop shadow, the felt
/// texture (mirrored tiles, so no seam shows) and an optional dashed stitch (Warm Gold
/// unless told otherwise). The family app has no night veil.
struct FeltPatch<Content: View>: View {
    let felt: Felt
    let shape: FeltShape
    let elevation: CGFloat
    var stitched = false
    var stitchColor = Palette.warmGold
    var pressed = false
    @ViewBuilder let content: Content

    var body: some View {
        content
            .background { FeltFill(felt: felt) }
            .overlay {
                if stitched {
                    StitchLine(shape: shape).stroke(stitchColor, style: stitchStyle)
                }
            }
            .clipShape(shape.shape)
            .feltShadow(elevation: pressed ? elevation * feltPressedElevationShare : elevation)
            .scaleEffect(pressed ? feltPressedScale : 1)
    }
}

extension View {
    /// The felt's drop shadow for `elevation` (Android dp): a soft Deep Indigo, never black,
    /// under the drawn shape only.
    func feltShadow(elevation: CGFloat) -> some View {
        compositingGroup()
            .shadow(color: Palette.deepIndigo.opacity(feltShadowAlpha * 0.6), radius: elevation * 0.6, x: 0, y: elevation * 0.4)
    }
}

/// The felt itself: the texture tiled (or the felt's plain colour without it), lifted for
/// pills; gold and notice felt are their colour multiplied by the ivory felt's grain.
struct FeltFill: View {
    let felt: Felt

    var body: some View {
        switch felt {
        case .gold: DyedFelt(color: Palette.warmGold)
        case .notice: DyedFelt(color: Palette.notice)
        case .ivory, .ivoryLight, .indigo: PlainFelt(felt: felt)
        }
    }
}

private struct PlainFelt: View {
    let felt: Felt

    var body: some View {
        ZStack {
            if let tile = FeltTexture.tile(felt) {
                Image(uiImage: tile).resizable(resizingMode: .tile)
            } else {
                felt == .indigo ? Palette.deepIndigo : Palette.warmIvory
            }
            if felt == .ivoryLight {
                Palette.lightFeltTint
            }
        }
    }
}

/// A colour with the ivory felt's grain multiplied over it.
private struct DyedFelt: View {
    let color: Color

    var body: some View {
        ZStack {
            color
            if let tile = FeltTexture.tile(.ivory) {
                Image(uiImage: tile).resizable(resizingMode: .tile).blendMode(.multiply)
            }
        }
        .compositingGroup()
    }
}

/// The stitch's path: a rounded rectangle `stitchInset` inside the felt.
private struct StitchLine: Shape {
    let shape: FeltShape

    func path(in rect: CGRect) -> Path {
        Path(roundedRect: rect.insetBy(dx: stitchInset, dy: stitchInset), cornerRadius: max(shape.cornerRadius - stitchInset, 0), style: .circular)
    }
}

/// The felt textures as mirrored 2 x 2 tiles (Android's `TileMode.Mirror`), drawn at the
/// Pixel's density so the felt's grain is as large as on Android.
@MainActor
enum FeltTexture {
    /// Device pixels per point the textures are drawn at (the Pixel's 420 dpi).
    private static let density: CGFloat = 420.0 / 160.0
    private static var tiles: [Felt: UIImage] = [:]

    static func tile(_ felt: Felt) -> UIImage? {
        if let cached = tiles[felt] { return cached }
        let name = felt == .indigo ? "felt_texture_indigo" : "felt_texture_ivory"
        guard let source = AndroidAsset.image(name), let mirrored = mirroredTile(source) else { return nil }
        tiles[felt] = mirrored
        return mirrored
    }

    private static func mirroredTile(_ source: UIImage) -> UIImage? {
        guard let cgImage = source.cgImage else { return nil }
        let width = CGFloat(cgImage.width)
        let height = CGFloat(cgImage.height)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        let image = UIGraphicsImageRenderer(size: CGSize(width: 2 * width, height: 2 * height), format: format).image { context in
            let flat = UIImage(cgImage: cgImage)
            let quadrants: [(flipX: Bool, flipY: Bool)] = [(false, false), (true, false), (false, true), (true, true)]
            for quadrant in quadrants {
                context.cgContext.saveGState()
                context.cgContext.translateBy(x: quadrant.flipX ? 2 * width : 0, y: quadrant.flipY ? 2 * height : 0)
                context.cgContext.scaleBy(x: quadrant.flipX ? -1 : 1, y: quadrant.flipY ? -1 : 1)
                flat.draw(in: CGRect(x: 0, y: 0, width: width, height: height))
                context.cgContext.restoreGState()
            }
        }
        return image.cgImage.map { UIImage(cgImage: $0, scale: density, orientation: .up) }
    }
}

/// A felt patch as a button: pressed, it sinks in (smaller shadow, slightly smaller);
/// disabled, it fades.
struct FeltButtonStyle: ButtonStyle {
    let felt: Felt
    let shape: FeltShape
    let elevation: CGFloat
    var stitched = false
    var stitchColor = Palette.warmGold

    func makeBody(configuration: Configuration) -> some View {
        FeltButtonBody(style: self, isPressed: configuration.isPressed) { configuration.label }
    }
}

private struct FeltButtonBody<Label: View>: View {
    let style: FeltButtonStyle
    let isPressed: Bool
    @ViewBuilder let label: Label

    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        FeltPatch(
            felt: style.felt, shape: style.shape, elevation: style.elevation,
            stitched: style.stitched, stitchColor: style.stitchColor, pressed: isPressed
        ) { label }
            .opacity(isEnabled ? 1 : 0.5)
            .animation(.easeOut(duration: 0.1), value: isPressed)
    }
}
