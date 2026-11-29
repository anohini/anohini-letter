import FamilyCore
import SwiftUI

/// A one-line text field on the felt (Android `LetterTextField`): its label above in quiet
/// ink (Deep Indigo while focused), the words in the felt face on a light felt tint, a
/// rounded outline like the pills, and an optional supporting line at the end (the "n/80"
/// counter). The limits are applied by the model.
struct FeltTextField: View {
    let label: String
    @Binding var text: String
    var style = LetterType.bodyLarge
    var supporting: String?
    var keyboard: UIKeyboardType = .default
    var capitalization: TextInputAutocapitalization = .sentences
    var contentType: UITextContentType?
    var submitLabel: SubmitLabel = .done
    var onSubmit: () -> Void = {}

    @FocusState private var focused: Bool
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .letterFont(LetterType.labelMedium)
                .foregroundStyle(focused ? Palette.ink : Palette.inkQuiet)
                .accessibilityHidden(true)
            TextField("", text: $text)
                .letterFont(style)
                .foregroundStyle(isEnabled ? Palette.ink : Palette.inkQuiet)
                .tint(Palette.ink)
                .keyboardType(keyboard)
                .textInputAutocapitalization(capitalization)
                .textContentType(contentType)
                .autocorrectionDisabled(keyboard == .numberPad)
                .submitLabel(submitLabel)
                .onSubmit(onSubmit)
                .focused($focused)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .background { RoundedRectangle(cornerRadius: 16).fill(Palette.lightFeltTint) }
                .overlay {
                    RoundedRectangle(cornerRadius: 16)
                        .strokeBorder(focused ? Palette.ink : Palette.inkQuiet, lineWidth: focused ? 2 : 1)
                }
                .accessibilityLabel(label)
            if let supporting {
                Text(supporting)
                    .letterFont(LetterType.labelMedium)
                    .foregroundStyle(Palette.inkQuiet)
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
    }
}

/// A button at the foot of a `FeltDialog`; `main` is the Deep Indigo pill.
struct FeltDialogAction: Identifiable {
    let label: String
    var main = false
    let action: () -> Void

    var id: String { label }
}

/// A dialog cut from stitched ivory felt (Android `FeltDialog`/`LetterDialog`), over the
/// screen it belongs to: a title (a heading for VoiceOver), its content, and the actions as
/// felt pills at the end (stacked at large text sizes). A tap outside dismisses it.
struct FeltDialog<Content: View>: View {
    let title: String
    let actions: [FeltDialogAction]
    let onDismiss: () -> Void
    @ViewBuilder let content: Content

    var body: some View {
        ZStack {
            Palette.dialogScrim
                .ignoresSafeArea()
                .onTapGesture(perform: onDismiss)
                .accessibilityHidden(true)
            FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: 24), elevation: 12, stitched: true) {
                VStack(alignment: .leading, spacing: 16) {
                    Text(title)
                        .letterFont(LetterType.titleLarge)
                        .foregroundStyle(Palette.ink)
                        .accessibilityAddTraits(.isHeader)
                    content
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 8) {
                            Spacer(minLength: 0)
                            actionPills
                        }
                        VStack(alignment: .trailing, spacing: 8) { actionPills }
                            .frame(maxWidth: .infinity, alignment: .trailing)
                    }
                }
                .padding(24)
            }
            .frame(maxWidth: 480)
            .padding(.horizontal, 24)
        }
        // One modal container: the trait on loose children would leave only one of them reachable.
        .accessibilityElement(children: .contain)
        .accessibilityAddTraits(.isModal)
        .transition(.opacity)
    }

    @ViewBuilder
    private var actionPills: some View {
        ForEach(actions) { action in
            LetterPillButton(label: action.label, emphasized: action.main, action: action.action)
        }
    }
}

/// One line of body text in a dialog.
struct DialogBody: View {
    let text: String

    var body: some View {
        Text(text).letterFont(LetterType.bodyLarge).foregroundStyle(Palette.ink)
    }
}
