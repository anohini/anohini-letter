/// An sRGB colour as the brand gives it: channels 0...1, with no UI framework attached
/// (the app turns it into a SwiftUI `Color`). Immutable. Same as the kiosk's KioskCore.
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

    /// This colour taken `fraction` (0...1) of the way towards `other` in the Oklab colour
    /// space, as Compose's `lerp(Color, Color, Float)` mixes (so both apps sew one thread).
    public func mixed(towards other: BrandColor, fraction: Double) -> BrandColor {
        func mix(_ from: Double, _ to: Double) -> Double { from + (to - from) * fraction }
        let start = Oklab(self)
        let end = Oklab(other)
        let mixed = Oklab(lightness: mix(start.lightness, end.lightness), a: mix(start.a, end.a), b: mix(start.b, end.b))
        return mixed.srgb(alpha: mix(alpha, other.alpha))
    }

    /// `0xRRGGBB` of the colour, ignoring alpha.
    public var hexRGB: UInt32 {
        func byte(_ channel: Double) -> UInt32 { UInt32((min(max(channel, 0), 1) * 255).rounded()) }
        return byte(red) << 16 | byte(green) << 8 | byte(blue)
    }
}

/// Anohini brand tokens. Source of truth: anohini-docs/docs/BRAND.md (as Android's
/// `AnohiniColors`). No other colours are introduced; derived alphas of these are allowed.
public enum AnohiniColors {
    public static let deepIndigo = BrandColor(hex: 0x3E3C52)
    public static let warmGold = BrandColor(hex: 0xD2A64C)
    public static let softSilver = BrandColor(hex: 0xC4C5C7)
    public static let warmIvory = BrandColor(hex: 0xEFEAEA)
    /// Slightly lifted paper tone for cards on the ivory background.
    public static let paperRaised = BrandColor(hex: 0xFAF7F5)
    /// Muted indigo for secondary text (the kiosk's quiet ink).
    public static let inkMuted = BrandColor(hex: 0x6E6B80)
    /// Warm red reserved for anomaly notices only.
    public static let notice = BrandColor(hex: 0xB3261E)
}

/// Felt shadows are a soft Deep Indigo at this alpha, never black.
public let feltShadowAlpha = 0.45

/// Pills on a felt panel are its felt lifted towards raised paper by this much.
public let lightFeltAlpha = 0.45

/// Quiet words in the family app (times, hints): Deep Indigo at 80%. Ink Muted is only about
/// 4.1:1 on the ivory felt, below WCAG AA for small text on a phone (Android `LetterInkQuiet`).
public let quietInkAlpha = 0.8

/// The Notice red laid over the ivory felt: the texture still shows a little through it.
public let noticeFeltAlpha = 0.92

/// Silver thread is Soft Silver taken this far towards Deep Indigo, so it shows on ivory felt.
public let silverThreadDepth = 0.25

/// The family app's colour roles: always the day (ivory) ground; the family app has no night.
public enum FamilyInk {
    /// Words on the ivory felt and the ivory ground.
    public static let ink = AnohiniColors.deepIndigo
    /// Quiet words: times, hints, intros.
    public static let quiet = AnohiniColors.deepIndigo.withAlpha(quietInkAlpha)
    /// The notice patch's felt colour over the ivory felt; ivory words on it meet AA.
    public static let noticeFelt = AnohiniColors.notice.withAlpha(noticeFeltAlpha)
}
