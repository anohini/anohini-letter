import FamilyCore
import SwiftUI

/*
 * The felt pieces of the 2026-11-29 design (owner: "UI/UX is what wins"), sized as the
 * mockups give them (CSS px = pt): a felt fill cut to a rounded rectangle, a dashed stitch
 * inside its edge, and a soft Deep Indigo shadow (never black).
 */

/// A running stitch whose thread starts `inset` inside the felt's edge (the mockups'
/// `outline-offset` less the thread's width), dashes twice as long as the thread is wide.
struct Stitch: Equatable {
    let color: Color
    var width: CGFloat = 1.5
    var inset: CGFloat = 3.5

    var style: StrokeStyle {
        StrokeStyle(lineWidth: width, lineCap: .butt, dash: [width * 2, width])
    }

    /// The route's thread at the mockups' strength: gold on the home terminal, silver in the cloud.
    static func route(_ source: CaptionSource, width: CGFloat = 1.5, inset: CGFloat = 3.5) -> Stitch {
        let color = source == .onDevice ? Palette.warmGold.opacity(0.9) : Palette.softSilver.opacity(0.95)
        return Stitch(color: color, width: width, inset: inset)
    }

    /// The quiet indigo stitch on buttons.
    static func quiet(inset: CGFloat = 4.5) -> Stitch {
        Stitch(color: Palette.deepIndigo.opacity(0.35), width: 1.5, inset: inset)
    }
}

/// A drop shadow as the mockups write it (`box-shadow: 0 y blur`), in Deep Indigo at `alpha`.
struct Shade: Equatable {
    let y: CGFloat
    let blur: CGFloat
    let alpha: Double

    /// A home's card, the Send button.
    static let card = Shade(y: 4, blur: 10, alpha: 0.30)
    static let button = Shade(y: 4, blur: 10, alpha: 0.40)
    /// Name patches, small pills.
    static let patch = Shade(y: 2, blur: 5, alpha: 0.35)
    /// The sun tag.
    static let tag = Shade(y: 2, blur: 4, alpha: 0.30)
    /// Paper and pictures lying on felt.
    static let paper = Shade(y: 1, blur: 3, alpha: 0.25)
    static let letter = Shade(y: 3, blur: 7, alpha: 0.25)
    /// Home tiles, the gold buttons at a screen's foot.
    static let tile = Shade(y: 3, blur: 7, alpha: 0.40)
    static let footButton = Shade(y: 3, blur: 7, alpha: 0.35)
}

extension View {
    /// Cut from `felt` with `radius` corners, stitched and shaded as given.
    func felted(_ felt: Felt, radius: CGFloat, stitch: Stitch? = nil, shade: Shade? = nil) -> some View {
        background { FeltFill(felt: felt) }
            .overlay {
                if let stitch {
                    StitchOutline(radius: radius, stitch: stitch)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
            .shade(shade)
    }

    /// The soft Deep Indigo shadow under the drawn shape only.
    @ViewBuilder
    func shade(_ shade: Shade?) -> some View {
        if let shade {
            compositingGroup()
                .shadow(color: Palette.deepIndigo.opacity(shade.alpha), radius: shade.blur / 2, x: 0, y: shade.y)
        } else {
            self
        }
    }
}

/// The stitch's path: a rounded rectangle `stitch.inset` inside the felt.
struct StitchOutline: View {
    let radius: CGFloat
    let stitch: Stitch

    var body: some View {
        RoundedRectangle(cornerRadius: radius, style: .continuous)
            .inset(by: stitch.inset + stitch.width / 2)
            .stroke(stitch.color, style: stitch.style)
    }
}

/// A button that only sinks in a touch when pressed (the felt look stays the label's).
struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        PressBody(configuration: configuration)
    }
}

private struct PressBody: View {
    let configuration: ButtonStyleConfiguration

    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.98 : 1)
            .opacity(isEnabled ? (configuration.isPressed ? 0.9 : 1) : 0.5)
            .animation(.easeOut(duration: 0.1), value: configuration.isPressed)
    }
}
