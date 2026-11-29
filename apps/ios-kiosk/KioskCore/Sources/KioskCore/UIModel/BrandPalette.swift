/// An sRGB colour as the brand gives it: channels 0...1, with no UI framework attached
/// (the app turns it into a SwiftUI `Color`). Immutable.
public struct BrandColor: Equatable, Hashable, Sendable {
    public let red: Double
    public let green: Double
    public let blue: Double
    public let alpha: Double

    public init(red: Double, green: Double, blue: Double, alpha: Double = 1) {
        self.red = red
        self.green = green
        self.blue = blue
        self.alpha = alpha
    }

    /// `0xRRGGBB`, as the brand book writes it.
    public init(hex: UInt32, alpha: Double = 1) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            alpha: alpha
        )
    }

    /// The same colour at `alpha`.
    public func withAlpha(_ alpha: Double) -> BrandColor {
        BrandColor(red: red, green: green, blue: blue, alpha: alpha)
    }

    /// `0xRRGGBB` of the colour, ignoring alpha.
    public var hexRGB: UInt32 {
        func byte(_ channel: Double) -> UInt32 { UInt32((min(max(channel, 0), 1) * 255).rounded()) }
        return byte(red) << 16 | byte(green) << 8 | byte(blue)
    }
}

/// Anohini brand tokens. Source of truth: anohini-docs/docs/BRAND.md (as Android's
/// `AnohiniColors`). Deep Indigo is the night and the ink, Warm Gold the sun, Soft Silver
/// the moon, Warm Ivory the paper a letter is written on. No other colours are introduced;
/// derived alphas of these are allowed.
public enum AnohiniColors {
    public static let deepIndigo = BrandColor(hex: 0x3E3C52)
    public static let warmGold = BrandColor(hex: 0xD2A64C)
    public static let softSilver = BrandColor(hex: 0xC4C5C7)
    public static let warmIvory = BrandColor(hex: 0xEFEAEA)
    /// Slightly lifted paper tone for cards on the ivory background.
    public static let paperRaised = BrandColor(hex: 0xFAF7F5)
    /// Muted indigo for secondary text.
    public static let inkMuted = BrandColor(hex: 0x6E6B80)
    /// Warm red reserved for anomaly notices only.
    public static let notice = BrandColor(hex: 0xB3261E)
}

/// At night the photos and the felt are veiled under Deep Indigo at this alpha.
public let nightPhotoDimAlpha = 0.4

/// Felt shadows are a soft Deep Indigo at this alpha, never black.
public let feltShadowAlpha = 0.45

/// Pills on a felt panel are its felt lifted towards raised paper by this much.
public let lightFeltAlpha = 0.45

private let dayHairlineAlpha = 0.12
private let nightHairlineAlpha = 0.28

/// Brand colour roles that flip between the day (ivory paper) and night (Deep Indigo)
/// grounds (Android's `BrandColors`); the kiosk UI reads these, so one switch turns it.
public struct BrandRoles: Equatable, Sendable {
    /// The screen itself.
    public let ground: BrandColor
    /// A sheet of letter paper on the ground (cards).
    public let paper: BrandColor
    /// Primary text.
    public let ink: BrandColor
    /// Secondary text.
    public let inkMuted: BrandColor
    /// 1 pt borders and rules.
    public let hairline: BrandColor
    /// Backdrop behind text that sits on a photo; callers apply their own alpha.
    public let scrim: BrandColor
    public let isNight: Bool

    public static let day = BrandRoles(
        ground: AnohiniColors.warmIvory,
        paper: AnohiniColors.paperRaised,
        ink: AnohiniColors.deepIndigo,
        inkMuted: AnohiniColors.inkMuted,
        hairline: AnohiniColors.deepIndigo.withAlpha(dayHairlineAlpha),
        scrim: AnohiniColors.paperRaised,
        isNight: false
    )

    public static let night = BrandRoles(
        ground: AnohiniColors.deepIndigo,
        paper: AnohiniColors.deepIndigo,
        ink: AnohiniColors.warmIvory,
        inkMuted: AnohiniColors.softSilver,
        hairline: AnohiniColors.softSilver.withAlpha(nightHairlineAlpha),
        scrim: AnohiniColors.deepIndigo,
        isNight: true
    )

    public static func forNight(_ night: Bool) -> BrandRoles {
        night ? .night : .day
    }
}
