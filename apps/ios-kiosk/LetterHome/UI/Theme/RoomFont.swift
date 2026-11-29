import KioskCore
import SwiftUI
import UIKit

/// The single text face of the felt UI: Zen Maru Gothic (SIL OFL 1.1, The Zen Maru Gothic
/// Project Authors), Medium and Bold, bundled from the Android kiosk by
/// `scripts/sync-android-assets.sh` and registered through `UIAppFonts`
/// (`Config/LetterHome-Info.plist`). Without the files the system font stands in.
enum RoomFont {
    static func postScriptName(_ weight: RoomFontWeight) -> String {
        switch weight {
        case .medium: "ZenMaruGothic-Medium"
        case .bold: "ZenMaruGothic-Bold"
        }
    }

    /// `style` at `scale` (the room's font scale, `roomFontScale`).
    static func font(_ style: RoomTextStyle, scale: CGFloat) -> Font {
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
    /// The felt UI's font scale (1 at the default text size); the room screen sets it.
    @Entry var roomFontScale: CGFloat = 1
}

extension View {
    /// Room text in `style`: its face, size and line height at the room's font scale.
    func roomFont(_ style: RoomTextStyle) -> some View {
        modifier(RoomFontModifier(style: style))
    }
}

private struct RoomFontModifier: ViewModifier {
    let style: RoomTextStyle
    @Environment(\.roomFontScale) private var scale

    func body(content: Content) -> some View {
        content
            .font(RoomFont.font(style, scale: scale))
            .lineSpacing(style.extraLineSpacing * scale)
    }
}
