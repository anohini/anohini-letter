import FamilyCore
import PhotosUI
import SwiftUI

let closeLabel = "Close"
let sendingLabel = "Sending..."
let wordsPlaceholder = "A few words for the frame"
let senderNamePlaceholder = "Your name"

/// Send (the gold button on Home), full screen on the felt: the homes as felt tiles in two
/// columns (tap to choose; one home is chosen already, with two or more none is), then the
/// photo (choose one; it shows in a Deep Indigo felt frame with a cross and "Change"), a few
/// words for the frame (with a photo only, 80 characters) and the sender's name, the line
/// saying whose frame it goes up on, and the gold "Send to Mom" button, on once a photo and
/// a home are chosen (opened from a home's photos, that home is chosen). The chosen photo is resized right after picking and held in memory
/// only, until it is sent, cleared or this screen is left. After a send Home shows a short
/// confirmation; a home that was missed keeps the photo here, with only that home chosen.
struct SendScreen: View {
    let model: FamilyModel

    @State private var form: SendForm

    init(model: FamilyModel) {
        self.model = model
        _form = State(initialValue: model.demoSendForm ?? SendForm(targets: .start(model.homes, choosing: model.screens.sendChoosing)))
    }

    var body: some View {
        let current = form.within(model.homes)
        ZStack {
            FeltFill(felt: .ivory).ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    PlainIconButton(systemImage: "xmark", label: closeLabel, color: Palette.inkMuted, action: { model.closeSend() })
                        .padding(.leading, -8)
                    HomeTiles(model: model, targets: current.targets) { form = form.toggling($0) }
                        .disabled(current.isSending)
                    PhotoSlot(form: current, onPicked: pick, onClear: { form = form.clearingPhoto() })
                        .padding(.top, 6)
                    if current.photo != nil {
                        WordsFields(model: model)
                            .padding(.top, 14)
                            .disabled(current.isSending)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 4)
                .padding(.bottom, 16)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .safeAreaInset(edge: .bottom) {
            SendFoot(form: current) { send(current) }
                .padding(.horizontal, 20)
                .padding(.bottom, 8)
        }
    }

    /// Reads and resizes the picked photo right away (in memory only); nothing is uploaded.
    private func pick(_ item: PhotosPickerItem) {
        let picking = form.picking()
        guard picking.pick != form.pick else { return }
        form = picking
        let photo = PickedPhoto {
            guard let data = try await item.loadTransferable(type: Data.self) else { throw PhotoError.unreadable }
            return data
        }
        Task {
            let preparation = await model.preparePhoto(photo)
            form = form.prepared(preparation, pick: picking.pick, id: UUID().uuidString)
        }
    }

    private func send(_ current: SendForm) {
        guard current.canSend, let chosen = current.photo else { return }
        form = current.sending()
        Task {
            let result = await model.sendPhoto(chosen.photo, to: current.targets)
            let after = form.sent(result)
            if result.failed.isEmpty {
                model.closeSend(confirmation: after.message)
            } else {
                form = after
            }
        }
    }
}

/// Above the button whose frame it goes up on (or why it could not go), then the gold button.
private struct SendFoot: View {
    let form: SendForm
    let action: () -> Void

    var body: some View {
        VStack(spacing: 12) {
            if let message = form.message {
                Text(message)
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.ink)
                    .multilineTextAlignment(.center)
            } else if let line = frameLine(form.targets) {
                Text(line)
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.inkQuiet)
                    .multilineTextAlignment(.center)
            }
            GoldButton(
                label: form.isSending ? sendingLabel : sendButtonLabel(form.targets),
                systemImage: "paperplane",
                busy: form.isSending,
                action: action
            )
            .disabled(!form.canSend && !form.isSending)
            .allowsHitTesting(!form.isSending)
        }
        .frame(maxWidth: .infinity)
    }
}

/// A few words for the frame (two lines, 80 characters, the counter under it) and, beside the
/// counter, the sender's name (remembered on this phone).
private struct WordsFields: View {
    let model: FamilyModel

    @FocusState private var wordsFocused: Bool

    var body: some View {
        let draft = model.photoNote
        VStack(alignment: .leading, spacing: 6) {
            TextField(wordsPlaceholder, text: Binding(get: { draft.message }, set: model.photoMessageChanged), axis: .vertical)
                .lineLimit(2, reservesSpace: true)
                .letterFont(FeltType.words)
                .foregroundStyle(Palette.ink)
                .tint(Palette.ink)
                .focused($wordsFocused)
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
                .paperField(radius: 14, focused: wordsFocused)
                .accessibilityLabel(wordsPlaceholder)
            HStack(spacing: 8) {
                Text("From")
                    .letterFont(FeltType.tiny)
                    .foregroundStyle(Palette.inkQuiet)
                    .accessibilityHidden(true)
                TextField(senderNamePlaceholder, text: Binding(get: { draft.name }, set: model.photoNameChanged))
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.ink)
                    .tint(Palette.ink)
                    .textContentType(.givenName)
                    .textInputAutocapitalization(.words)
                    .frame(maxWidth: 160)
                    .accessibilityLabel(senderNamePlaceholder)
                Spacer()
                Text(photoNoteCounter(draft.message))
                    .letterFont(FeltType.tiny)
                    .foregroundStyle(Palette.inkQuiet)
                    .accessibilityLabel("\(draft.message.utf16.count) of \(photoNoteMaxChars) characters")
            }
        }
    }
}
