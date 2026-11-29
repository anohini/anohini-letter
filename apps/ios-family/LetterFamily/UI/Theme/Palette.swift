import FamilyCore
import SwiftUI

extension Color {
    /// A brand colour (sRGB) as a SwiftUI colour.
    init(_ brand: BrandColor) {
        self.init(.sRGB, red: brand.red, green: brand.green, blue: brand.blue, opacity: brand.alpha)
    }
}

/// The brand tokens and the family app's derived colours, as SwiftUI colours. Every value is
/// a brand token or a derived alpha of one (docs/design-system.md). The family app always
/// stays on ivory.
enum Palette {
    static let deepIndigo = Color(AnohiniColors.deepIndigo)
    static let warmGold = Color(AnohiniColors.warmGold)
    static let softSilver = Color(AnohiniColors.softSilver)
    static let warmIvory = Color(AnohiniColors.warmIvory)
    static let paperRaised = Color(AnohiniColors.paperRaised)
    static let notice = Color(AnohiniColors.notice)
    /// Ink Muted: icons, dashed edges and dots (quiet words use `inkQuiet`, which meets AA).
    static let inkMuted = Color(AnohiniColors.inkMuted)

    /// Words on the ivory felt and the ivory ground.
    static let ink = Color(FamilyInk.ink)
    /// Quiet words: times, hints, intros (Deep Indigo at 80%).
    static let inkQuiet = Color(FamilyInk.quiet)
    /// The notice patch's felt colour over the ivory felt.
    static let noticeFelt = Color(FamilyInk.noticeFelt)
    /// Pills are their felt lifted towards raised paper by this tint.
    static let lightFeltTint = Color(AnohiniColors.paperRaised.withAlpha(lightFeltAlpha))
    /// Behind a felt dialog: the ground veiled in Deep Indigo, never black.
    static let dialogScrim = Color(AnohiniColors.deepIndigo.withAlpha(0.4))

    /// The route's thread: gold on the home terminal, silver in the cloud.
    static func thread(_ source: CaptionSource) -> Color {
        Color(source.threadColor)
    }
}
