import FamilyCore
import SwiftUI

/*
 * The family app's felt controls, phone-sized (Android `LetterFelt.kt`, `LetterControls.kt`):
 * label pills (dialogs), pills with an icon and a word or two, and round icon-only buttons
 * (with a VoiceOver label). Every control keeps the 48 pt touch target.
 */

let letterTouchTarget: CGFloat = 48
private let pillElevation: CGFloat = 2
private let roundButtonSize: CGFloat = 40
private let roundIconSize: CGFloat = 20
private let pillIconSize: CGFloat = 17

/// A felt pill with words only (Android `LetterPillButton`). `emphasized` is the Deep Indigo
/// felt with ivory words (the screen's main action); otherwise the lighter ivory felt.
struct LetterPillButton: View {
    let label: String
    var emphasized = false
    var fullWidth = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .letterFont(LetterType.labelLarge)
                .foregroundStyle(emphasized ? Palette.warmIvory : Palette.ink)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)
                .padding(.vertical, 10)
                .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: letterTouchTarget)
        }
        .buttonStyle(FeltButtonStyle(
            felt: emphasized ? .indigo : .ivoryLight,
            shape: FeltShape(cornerRadius: letterTouchTarget / 2),
            elevation: pillElevation
        ))
    }
}

/// The inside of an icon pill: the icon and one or two words (also a `PhotosPicker` label).
struct IconPillLabel: View {
    let systemImage: String
    let label: String
    var emphasized = false
    var fullWidth = false

    var body: some View {
        let ink = emphasized ? Palette.warmIvory : Palette.ink
        HStack(spacing: 8) {
            Image(systemName: systemImage)
                .font(.system(size: pillIconSize, weight: .semibold))
                .foregroundStyle(ink)
                .accessibilityHidden(true)
            Text(label)
                .letterFont(LetterType.labelLarge)
                .foregroundStyle(ink)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 10)
        .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: letterTouchTarget)
    }
}

/// The felt style of an icon pill.
func iconPillStyle(emphasized: Bool) -> FeltButtonStyle {
    FeltButtonStyle(felt: emphasized ? .indigo : .ivoryLight, shape: FeltShape(cornerRadius: letterTouchTarget / 2), elevation: pillElevation)
}

/// A felt pill with an icon and one or two words (Android `LetterIconPill`). VoiceOver reads
/// the words as the button's label.
struct LetterIconPill: View {
    let systemImage: String
    let label: String
    var emphasized = false
    var fullWidth = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            IconPillLabel(systemImage: systemImage, label: label, emphasized: emphasized, fullWidth: fullWidth)
        }
        .buttonStyle(iconPillStyle(emphasized: emphasized))
    }
}

/// A round felt button with only an icon; `label` is what VoiceOver says (Android `LetterIconButton`).
struct LetterIconButton: View {
    let systemImage: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: roundIconSize, weight: .semibold))
                .foregroundStyle(Palette.ink)
                .frame(width: roundButtonSize, height: roundButtonSize)
        }
        .buttonStyle(FeltButtonStyle(felt: .ivoryLight, shape: FeltShape(cornerRadius: roundButtonSize / 2), elevation: pillElevation))
        .frame(width: letterTouchTarget, height: letterTouchTarget)
        .contentShape(Rectangle())
        .accessibilityLabel(label)
    }
}
