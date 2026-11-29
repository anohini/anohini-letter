/// Zen Maru Gothic's text box per em (hhea ascender 1160 + descender 288 of 1000 units, both
/// bundled weights, no line gap). One line of text is this tall whatever its line height.
public let feltFontBoxEm = 1.448

/// The two bundled weights; nothing else is synthesized.
public enum FeltFontWeight: Sendable {
    case medium
    case bold
}

/// One style of the family app's type: size and line height in points (Android sp), weight.
public struct LetterTextStyle: Equatable, Sendable {
    public let size: Double
    public let lineHeight: Double
    public let weight: FeltFontWeight

    public init(size: Double, lineHeight: Double, weight: FeltFontWeight = .medium) {
        self.size = size
        self.lineHeight = lineHeight
        self.weight = weight
    }

    /// Spacing to add between lines so they are `lineHeight` apart (negative when the
    /// font's box is taller than the line; iOS clamps that to zero).
    public var extraLineSpacing: Double { lineHeight - size * feltFontBoxEm }
}

/// The family scale (Android `AnohiniTypography`): standard Material 3 sizes for a phone held
/// in the hand, every slot in the felt face. Bold for titles and buttons, Medium for the rest.
public enum LetterType {
    public static let headlineLarge = LetterTextStyle(size: 30, lineHeight: 40, weight: .bold)
    public static let headlineMedium = LetterTextStyle(size: 24, lineHeight: 32, weight: .bold)
    public static let titleLarge = LetterTextStyle(size: 20, lineHeight: 28, weight: .bold)
    public static let titleMedium = LetterTextStyle(size: 17, lineHeight: 24, weight: .bold)
    public static let titleSmall = LetterTextStyle(size: 15, lineHeight: 22, weight: .bold)
    public static let bodyLarge = LetterTextStyle(size: 17, lineHeight: 26)
    public static let bodyMedium = LetterTextStyle(size: 15, lineHeight: 23)
    public static let bodySmall = LetterTextStyle(size: 13, lineHeight: 19)
    public static let labelLarge = LetterTextStyle(size: 16, lineHeight: 22, weight: .bold)
    public static let labelMedium = LetterTextStyle(size: 13, lineHeight: 18)
    public static let labelSmall = LetterTextStyle(size: 12, lineHeight: 16)
    /// Ano's letter on the felt paper: Medium 19/33, generous.
    public static let letter = LetterTextStyle(size: 19, lineHeight: 33)
}
