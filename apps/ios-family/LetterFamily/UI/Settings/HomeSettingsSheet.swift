import FamilyCore
import SwiftUI

let removeHomeLabel = "Remove this home from this phone"

/// A home's settings (from "..." on its detail, or "Call" without a number), a felt sheet
/// with few words: the name patch and Rename; the picture character (its row opens the
/// character screen: make, change or remove it, with consent); "Mom's number for Call",
/// kept on this phone only; and "Remove this home from this phone" (asks first). Rename and
/// Remove ask in a felt dialog over the sheet.
struct HomeSettingsSheet: View {
    let model: FamilyModel
    let home: Home
    let focusPhone: Bool

    @State private var dialog: HomeDialog?
    @State private var renameText = ""
    @FocusState private var phoneFocused: Bool

    var body: some View {
        ZStack {
            VStack(alignment: .leading, spacing: 20) {
                HStack(spacing: 12) {
                    NamePatch(label: home.label, size: .sheet)
                        .accessibilityAddTraits(.isHeader)
                    Button {
                        renameText = home.label
                        dialog = .rename(home)
                    } label: {
                        Image(systemName: "pencil")
                            .font(.system(size: 17, weight: .medium))
                            .foregroundStyle(Palette.ink)
                            .frame(width: letterTouchSize, height: letterTouchSize)
                            .background(Circle().fill(Palette.paperRaised.opacity(0.7)))
                    }
                    .buttonStyle(PressStyle())
                    .accessibilityLabel("\(renameLabel) \(home.label)")
                }
                if let pictures = model.pictures(for: home) {
                    CharacterRow(home: home, character: pictures.state.character) {
                        model.closeSettings()
                        model.openCharacter(home.householdId)
                    }
                }
                PhoneField(
                    label: phoneFieldLabel(home.label),
                    number: Binding(get: { model.phoneNumbers[home.householdId] ?? "" }, set: { model.phoneChanged(home.householdId, $0) }),
                    focus: $phoneFocused,
                    field: true
                )
                Spacer(minLength: 12)
                Button { dialog = .remove(home) } label: {
                    Text(removeHomeLabel)
                        .letterFont(FeltType.smallButton)
                        .foregroundStyle(Palette.notice)
                        .padding(.horizontal, 16)
                        .frame(minHeight: letterTouchSize)
                }
                .buttonStyle(PressStyle())
                .frame(maxWidth: .infinity)
            }
            .padding(.horizontal, 20)
            .padding(.top, 28)
            .padding(.bottom, 12)
            // The phone pad has no return key: a tap beside the field puts it away.
            .background { Color.clear.contentShape(Rectangle()).onTapGesture { phoneFocused = false } }
            .accessibilityHidden(dialog != nil)
            dialogView
        }
        .animation(.easeInOut(duration: 0.15), value: dialog)
        .onAppear {
            guard focusPhone else { return }
            // After the sheet has risen, so the keyboard comes up with it.
            Task {
                try? await Task.sleep(nanoseconds: 450_000_000)
                phoneFocused = true
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(homeSettingsLabel(home.label))
        .presentationDetents([.fraction(0.72), .large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(28)
        .presentationBackground { FeltFill(felt: .ivory) }
    }

    @ViewBuilder
    private var dialogView: some View {
        switch dialog {
        case let .rename(home):
            RenameHomeDialog(home: home, text: $renameText, onSave: {
                model.renameHome(home.householdId, to: renameText)
                dialog = nil
            }, onDismiss: { dialog = nil })
        case let .remove(home):
            RemoveHomeDialog(home: home, onRemove: {
                dialog = nil
                model.closeSettings()
                model.removeHome(home.householdId)
            }, onDismiss: { dialog = nil })
        case nil:
            EmptyView()
        }
    }
}

/// The picture character: in a Deep Indigo felt ring, whether she is in Ano's pictures, and
/// "Change" (or "Add") to the character screen.
private struct CharacterRow: View {
    let home: Home
    let character: CharacterImage?
    let onOpen: () -> Void

    var body: some View {
        HStack(spacing: 14) {
            Group {
                if let character {
                    CharacterAvatar(jpeg: character.jpeg, size: 52)
                } else {
                    Text(String(home.label.prefix(1)))
                        .letterFont(FeltType.nameSheet)
                        .foregroundStyle(Palette.ink)
                        .frame(width: 52, height: 52)
                        .background(Circle().fill(Palette.paperRaised))
                }
            }
            .padding(4)
            .background { FeltFill(felt: .indigo) }
            .clipShape(Circle())
            .shade(.patch)
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(character == nil ? noCharacterRowTitle : characterRowTitle)
                    .letterFont(FeltType.fieldLabel)
                    .foregroundStyle(Palette.ink)
                Text(characterRowNote(home.label))
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.inkQuiet)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            Button(action: onOpen) {
                Text(character == nil ? "Add" : "Change")
                    .letterFont(FeltType.smallButton)
                    .underline()
                    .foregroundStyle(Palette.ink)
                    .padding(.horizontal, 6)
                    .frame(minHeight: letterTouchSize)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(character == nil ? "Add \(home.label) to Ano's pictures" : "Change \(possessive(home.label)) picture character")
        }
    }
}

/// "Mom's number for Call" with a phone, the number on paper (phone keyboard), and
/// "Kept on this phone only." under it.
struct PhoneField<Focus: Hashable>: View {
    let label: String
    var placeholder = ""
    @Binding var number: String
    var focus: FocusState<Focus>.Binding
    let field: Focus

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 8) {
                Image(systemName: "phone")
                    .font(.system(size: 14, weight: .semibold))
                Text(label).letterFont(FeltType.fieldLabel)
            }
            .foregroundStyle(Palette.ink)
            .accessibilityHidden(true)
            TextField(placeholder, text: $number)
                .letterFont(FeltType.field)
                .foregroundStyle(Palette.ink)
                .tint(Palette.ink)
                .keyboardType(.phonePad)
                .textContentType(.telephoneNumber)
                .focused(focus, equals: field)
                .padding(.horizontal, 14)
                .padding(.vertical, 12)
                .paperField(radius: 12, focused: focus.wrappedValue == field)
                .accessibilityLabel(label)
                .accessibilityHint(phoneKeptText)
            Text(phoneKeptText)
                .letterFont(FeltType.tiny)
                .foregroundStyle(Palette.inkQuiet)
                .accessibilityHidden(true)
        }
    }
}
