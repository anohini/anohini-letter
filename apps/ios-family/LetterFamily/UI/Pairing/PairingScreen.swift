import FamilyCore
import SwiftUI

let pairingCodeLabel = "Code on the home screen"
let pairingWorkingLabel = "Pairing..."

/// Pairing a home (the first run, or "+" on Home), on the felt: the Anohini symbol, "Type
/// the code from the home screen.", six Deep Indigo code boxes, "Who lives there?" with the
/// quick names (Mom, Dad, Grandma, Grandpa), the home's phone number for "Call" (optional,
/// kept on this phone only), and the gold "Pair with Mom's home". Adding a further home
/// shows a cross to go back. Then Home, with the new home's card.
struct PairingScreen: View {
    let model: FamilyModel
    let canCancel: Bool

    @FocusState private var focus: PairingField?

    var body: some View {
        let form = model.pairingForm
        ZStack {
            FeltFill(felt: .ivory).ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 26) {
                    if canCancel {
                        PlainIconButton(systemImage: "xmark", label: closeLabel, color: Palette.inkMuted, action: model.cancelAddingHome)
                            .padding(.leading, -8)
                            .disabled(form.isWorking)
                    }
                    Image("AnohiniSymbol")
                        .resizable()
                        .interpolation(.high)
                        .aspectRatio(195.0 / 96.0, contentMode: .fit)
                        .frame(height: 40)
                        .frame(maxWidth: .infinity)
                        .padding(.top, canCancel ? 0 : 26)
                        .accessibilityLabel("Anohini")
                    Text(pairingPrompt)
                        .letterFont(FeltType.prompt)
                        .foregroundStyle(Palette.ink)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                    CodeBoxes(model: model, code: form.codeInput, focus: $focus)
                        .disabled(form.isWorking)
                    NameField(model: model, form: form, focus: $focus)
                        .disabled(form.isWorking)
                    PhoneField(
                        label: pairingPhoneLabel(form.labelInput),
                        placeholder: pairingPhonePlaceholder,
                        number: Binding(get: { form.phoneInput }, set: model.pairingPhoneChanged),
                        focus: $focus,
                        field: PairingField.phone
                    )
                    .disabled(form.isWorking)
                }
                .padding(.horizontal, 24)
                .padding(.top, 8)
                .padding(.bottom, 16)
                // The number pads have no return key: a tap beside the fields puts them away.
                .background { Color.clear.contentShape(Rectangle()).onTapGesture { focus = nil } }
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 10) {
                if let message = form.message {
                    Text(message)
                        .letterFont(FeltType.quiet)
                        .foregroundStyle(Palette.ink)
                        .multilineTextAlignment(.center)
                }
                GoldButton(
                    label: form.isWorking ? pairingWorkingLabel : pairButtonLabel(form.labelInput),
                    busy: form.isWorking,
                    action: model.pair
                )
                .disabled(!form.canSubmit && !form.isWorking)
                .allowsHitTesting(!form.isWorking)
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 8)
        }
        .onAppear {
            // The code first; a code already there (the demo) leaves the screen in view.
            if model.pairingForm.codeInput.isEmpty { focus = .code }
        }
    }
}

/// Which field has the keyboard.
enum PairingField: Hashable {
    case code
    case name
    case phone
}

/// The six digits in Deep Indigo felt boxes stitched in gold, over one number field (the
/// keyboard's code suggestion fills it). VoiceOver hears the field, not the boxes.
private struct CodeBoxes: View {
    let model: FamilyModel
    let code: String
    var focus: FocusState<PairingField?>.Binding

    var body: some View {
        let digits = Array(code)
        ZStack {
            TextField("", text: Binding(get: { code }, set: model.codeChanged))
                .keyboardType(.numberPad)
                .textContentType(.oneTimeCode)
                .focused(focus, equals: .code)
                .foregroundStyle(.clear)
                .tint(.clear)
                .frame(height: 56)
                .accessibilityLabel(pairingCodeLabel)
                .accessibilityValue(code.map(String.init).joined(separator: " "))
            HStack(spacing: 8) {
                ForEach(0..<pairingCodeLength, id: \.self) { index in
                    let active = focus.wrappedValue == .code && index == min(digits.count, pairingCodeLength - 1)
                    Text(index < digits.count ? String(digits[index]) : "")
                        .letterFont(FeltType.code)
                        .foregroundStyle(Palette.warmIvory)
                        .frame(width: 44, height: 56)
                        .felted(
                            .indigo, radius: 10,
                            stitch: Stitch(color: Palette.warmGold.opacity(active ? 1 : 0.8), width: active ? 2 : 1.5, inset: 3.5),
                            shade: .patch
                        )
                }
            }
            .allowsHitTesting(false)
            .accessibilityHidden(true)
        }
        .frame(maxWidth: .infinity)
        .contentShape(Rectangle())
        .onTapGesture { focus.wrappedValue = .code }
    }
}

/// "Who lives there?", the name on paper, and the quick names under it.
private struct NameField: View {
    let model: FamilyModel
    let form: PairingForm
    var focus: FocusState<PairingField?>.Binding

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(whoLivesThereLabel)
                .letterFont(FeltType.fieldLabel)
                .foregroundStyle(Palette.ink)
                .accessibilityHidden(true)
            TextField("", text: Binding(get: { form.labelInput }, set: model.labelChanged))
                .letterFont(FeltType.nameField)
                .foregroundStyle(Palette.ink)
                .tint(Palette.ink)
                .textInputAutocapitalization(.words)
                .submitLabel(.next)
                .onSubmit { focus.wrappedValue = .phone }
                .focused(focus, equals: .name)
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
                .paperField(radius: 14, focused: focus.wrappedValue == .name)
                .accessibilityLabel(whoLivesThereLabel)
            PillFlowLayout(spacing: 8) {
                ForEach(quickHomeNames, id: \.self) { name in
                    Button { model.labelChanged(name) } label: {
                        Text(name)
                            .letterFont(FeltType.smallButton)
                            .foregroundStyle(Palette.ink)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                            .background(Capsule().fill(Palette.paperRaised.opacity(0.7)))
                            .overlay {
                                Capsule()
                                    .inset(by: 3.25)
                                    .stroke(Palette.deepIndigo.opacity(0.3), style: StrokeStyle(lineWidth: 1.5, dash: [3, 1.5]))
                            }
                    }
                    .buttonStyle(PressStyle())
                    .accessibilityAddTraits(form.labelInput == name ? .isSelected : [])
                }
            }
            .padding(.top, 4)
        }
    }
}
