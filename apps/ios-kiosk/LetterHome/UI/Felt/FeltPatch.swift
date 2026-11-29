import KioskCore
import SwiftUI

/// The felt the room UI is cut from.
enum Felt: Hashable {
    /// Warm ivory flocked felt: the cards and the menu panel.
    case ivory
    /// The same felt lifted towards raised paper: pills on a felt panel.
    case ivoryLight
    /// Deep Indigo felt: the pose Ano is in, a main button.
    case indigo
}

/// Felt cut to a rounded shape. With `openEnd` the trailing corners are square and the
/// stitch runs off the trailing edge, as for a panel flush with the screen edge.
struct FeltShape: Equatable {
    let cornerRadius: CGFloat
    var openEnd = false

    var shape: UnevenRoundedRectangle {
        UnevenRoundedRectangle(
            topLeadingRadius: cornerRadius,
            bottomLeadingRadius: cornerRadius,
            bottomTrailingRadius: openEnd ? 0 : cornerRadius,
            topTrailingRadius: openEnd ? 0 : cornerRadius,
            style: .circular
        )
    }
}

/// The running stitch: short round-capped dashes inset from the felt's edge.
private let stitchInset: CGFloat = 6
private let stitchStyle = StrokeStyle(lineWidth: 1.6, lineCap: .round, dash: [5, 5])

/// A felt button pressed in: its shadow shrinks to this share and it scales down a touch.
let feltPressedElevationShare: CGFloat = 0.25
private let feltPressedScale: CGFloat = 0.98

/// A raised felt patch (Android's `FeltPatch`): a soft Deep Indigo drop shadow, the felt
/// texture (mirrored tiles, so no seam shows), an optional dashed stitch (Warm Gold unless
/// told otherwise) and, at night, the room's Deep Indigo veil over all of it.
struct FeltPatch<Content: View>: View {
    let felt: Felt
    let shape: FeltShape
    let elevation: CGFloat
    var stitched = false
    var stitchColor = Palette.warmGold
    var pressed = false
    @ViewBuilder let content: Content

    @Environment(\.brand) private var brand

    var body: some View {
        content
            .background { FeltFill(felt: felt) }
            .overlay {
                if stitched {
                    StitchLine(shape: shape).stroke(stitchColor, style: stitchStyle)
                }
            }
            .overlay {
                if brand.isNight {
                    Palette.nightVeil.allowsHitTesting(false)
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

/// The felt itself: the texture tiled (or the felt's plain colour without it), lifted for pills.
private struct FeltFill: View {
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

/// The stitch's path: a rounded rectangle `stitchInset` inside the felt; an open end runs it
/// past the trailing edge, so it disappears under the screen edge.
private struct StitchLine: Shape {
    let shape: FeltShape

    func path(in rect: CGRect) -> Path {
        let right = shape.openEnd ? rect.width + shape.cornerRadius : rect.width - stitchInset
        let box = CGRect(x: stitchInset, y: stitchInset, width: right - stitchInset, height: rect.height - 2 * stitchInset)
        return Path(roundedRect: box, cornerRadius: max(shape.cornerRadius - stitchInset, 0), style: .circular)
    }
}

/// A straight running stitch across the felt, between sections.
struct StitchedDivider: View {
    var body: some View {
        Canvas { context, size in
            var line = Path()
            line.move(to: CGPoint(x: 0, y: size.height / 2))
            line.addLine(to: CGPoint(x: size.width, y: size.height / 2))
            context.stroke(line, with: .color(Palette.warmGold), style: stitchStyle)
        }
        .frame(height: stitchStyle.lineWidth * 2)
        .accessibilityHidden(true)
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
