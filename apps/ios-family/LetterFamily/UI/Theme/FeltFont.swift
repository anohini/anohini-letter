import FamilyCore
import SwiftUI
import UIKit

/// The family app's one text face: Zen Maru Gothic (SIL OFL 1.1, The Zen Maru Gothic
/// Project Authors), Medium and Bold, bundled from shared/designsystem by
/// `scripts/sync-android-assets.sh` and registered through `UIAppFonts`
/// (`Config/LetterFamily-Info.plist`). Without the files the system font stands in.
enum FeltFont {
    static func postScriptName(_ weight: FeltFontWeight) -> String {
        switch weight {
        case .medium: "ZenMaruGothic-Medium"
        case .bold: "ZenMaruGothic-Bold"
        }
    }

    /// `style` at `scale` (the user's text size).
    static func font(_ style: LetterTextStyle, scale: CGFloat) -> Font {
        .custom(postScriptName(style.weight), fixedSize: style.size * scale)
    }

    /// The font scale for a Dynamic Type size, as Android's font scale follows the user's
    /// text size: the body style's scaling, 1 at the default size.
    static func scale(for size: DynamicTypeSize) -> CGFloat {
        let traits = UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(size))
        return UIFontMetrics(forTextStyle: .body).scaledValue(for: 100, compatibleWith: traits) / 100
    }
}

extension EnvironmentValues {
    /// The felt face's scale (1 at the default text size); the root view sets it.
    @Entry var letterFontScale: CGFloat = 1
}

extension View {
    /// Text in `style`: its face, size and line height at the user's text size.
    func letterFont(_ style: LetterTextStyle) -> some View {
        modifier(LetterFontModifier(style: style))
    }
}

private struct LetterFontModifier: ViewModifier {
    let style: LetterTextStyle
    @Environment(\.letterFontScale) private var scale

    func body(content: Content) -> some View {
        content
            .font(FeltFont.font(style, scale: scale))
            .lineSpacing(max(style.extraLineSpacing * scale, 0))
    }
}
