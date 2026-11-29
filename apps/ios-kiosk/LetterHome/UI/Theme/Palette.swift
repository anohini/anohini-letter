import KioskCore
import SwiftUI

extension Color {
    /// A brand colour (sRGB) as a SwiftUI colour.
    init(_ brand: BrandColor) {
        self.init(.sRGB, red: brand.red, green: brand.green, blue: brand.blue, opacity: brand.alpha)
    }
}

/// The brand tokens and the felt UI's derived colours, as SwiftUI colours. Every value is a
/// brand token or a derived alpha of one (docs/design-system.md).
enum Palette {
    static let deepIndigo = Color(AnohiniColors.deepIndigo)
    static let warmGold = Color(AnohiniColors.warmGold)
    static let softSilver = Color(AnohiniColors.softSilver)
    static let warmIvory = Color(AnohiniColors.warmIvory)
    static let paperRaised = Color(AnohiniColors.paperRaised)
    static let inkMuted = Color(AnohiniColors.inkMuted)

    /// Text on ivory felt: always Deep Indigo, day and night (the felt never turns dark).
    static let feltInk = deepIndigo
    /// Quiet text on ivory felt (times, hints).
    static let feltInkMuted = inkMuted
    /// The room's night veil over the felt, the badges and the menu button.
    static let nightVeil = Color(AnohiniColors.deepIndigo.withAlpha(nightPhotoDimAlpha))
    /// Pills are their felt lifted towards raised paper by this tint.
    static let lightFeltTint = Color(AnohiniColors.paperRaised.withAlpha(lightFeltAlpha))
}

extension EnvironmentValues {
    /// The day or night brand roles; the room screen sets them from the room's shown phase.
    @Entry var brand: BrandRoles = .day
}
