import FamilyCore
import SwiftUI

/// The field says where the code is; no separate instruction.
let pairingCodeLabel = "Code on the home terminal"
/// Who lives in the home, as this phone calls it ("Mom"); blank: "Home".
let homeLabelFieldLabel = "Name for this home"
let pairingPrivacyText = "Words only, never camera images."

/// Joining a home (Android `PairingScreen`): the logo, the code field, the home's name and
/// "Pair" on felt, and one line on what is shared. Adding a further home ("Add a home")
/// shows the same with a round Back button.
struct PairingScreen: View {
    let model: FamilyModel
    let canCancel: Bool

    var body: some View {
        let form = model.pairingForm
        PaperBackground {
            ScrollView {
                VStack(spacing: 16) {
                    if canCancel {
                        LetterIconButton(systemImage: "arrow.left", label: backLabel, action: model.cancelAddingHome)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .disabled(form.isWorking)
                    }
                    StackedLogo()
                        .padding(.top, canCancel ? 0 : StackedLogo().clearSpace * 2)
                        .padding(.bottom, StackedLogo().clearSpace)
                    LetterFeltCard(spacing: 14) {
                        PairingForm(model: model, form: form)
                    }
                    QuietText(text: pairingPrivacyText)
                        .frame(maxWidth: .infinity)
                        .multilineTextAlignment(.center)
                }
                .padding(24)
            }
            .scrollDismissesKeyboard(.interactively)
        }
    }
}

private struct PairingForm: View {
    let model: FamilyModel
    let form: FamilyCore.PairingForm

    var body: some View {
        FeltTextField(
            label: pairingCodeLabel,
            text: Binding(get: { groupedPairingCode(form.codeInput) }, set: model.codeChanged),
            style: LetterType.headlineMedium,
            keyboard: .numberPad,
            capitalization: .never,
            contentType: .oneTimeCode
        )
        .disabled(form.isWorking)
        FeltTextField(
            label: homeLabelFieldLabel,
            text: Binding(get: { form.labelInput }, set: model.labelChanged),
            capitalization: .words,
            onSubmit: { if form.canSubmit { model.pair() } }
        )
        .disabled(form.isWorking)
        if let message = form.message {
            Text(message).letterFont(LetterType.bodyMedium).foregroundStyle(Palette.ink)
        }
        LetterPillButton(label: form.isWorking ? "Pairing..." : "Pair", emphasized: true, fullWidth: true, action: model.pair)
            .disabled(!form.canSubmit)
    }
}
