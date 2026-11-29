import FamilyCore
import PhotosUI
import SwiftUI

let photoIntroText = "Sent resized, without location data."
let photoNoteLabel = "A few words"
let senderNameLabel = "Your name"
let sendingLabel = "Sending..."

/// The second screen behind "Send" (Android `SendScreen` + `PhotoSection`), in steps (owner,
/// 2026-11-29: "separate choosing the picture from sending it"), on one felt card: the photo
/// (`PhotoChoice`), a few optional words and the sender's name, from the overview the home
/// chips (none chosen at first), then "Send", the only thing that sends: its progress shows
/// on the pill, then a short confirmation, and the form starts over. The chosen photo is
/// resized right after picking and held in memory only, until it is sent, cleared or this
/// screen is left. Below, the photos sent lately to the chosen home (long-press to remove).
/// The round Back button returns.
struct SendScreen: View {
    let model: FamilyModel
    let onBack: () -> Void

    @State private var form: SendForm
    @State private var removing: (householdId: String, photoId: String)?

    init(model: FamilyModel, initialTargets: SendTargets, onBack: @escaping () -> Void) {
        self.model = model
        self.onBack = onBack
        _form = State(initialValue: SendForm(targets: initialTargets))
    }

    var body: some View {
        let current = form.within(model.homes)
        ZStack {
            PaperBackground {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        LetterIconButton(systemImage: "arrow.left", label: backLabel, action: onBack)
                            .padding(.leading, -4)
                        LetterFeltCard(spacing: 14) { steps(current) }
                    }
                    .padding(.horizontal, screenPaddingHorizontal)
                    .padding(.vertical, 12)
                }
                .scrollDismissesKeyboard(.interactively)
            }
            .accessibilityHidden(removing != nil)
            if let removing {
                RemovePhotoDialog(onRemove: {
                    self.removing = nil
                    remove(removing)
                }, onDismiss: { self.removing = nil })
            }
        }
        .onAppear { current.targets.homes.forEach { model.feed(for: $0.householdId)?.startPhotos() } }
    }

    @ViewBuilder
    private func steps(_ current: SendForm) -> some View {
        PhotoChoice(form: current, onPicked: pick, onClear: { form = form.clearingPhoto() })
        PhotoNoteFields(model: model)
            .disabled(current.isSending)
        if current.targets.showsChips {
            HomeChips(targets: current.targets) { form = form.toggling($0) }
                .disabled(current.isSending)
        }
        SendPill(form: current) { send(current) }
        if let message = current.message {
            Text(message).letterFont(LetterType.bodyMedium).foregroundStyle(Palette.ink)
        }
        QuietText(text: photoIntroText)
        if let photosHome = current.targets.photosHomeId.flatMap(model.feed(for:)), !photosHome.state.photos.isEmpty {
            SentPhotoStrip(photos: photosHome.state.photos) { photoId in
                removing = (photosHome.householdId, photoId)
            }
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
            form = form.sent(result)
        }
    }

    private func remove(_ photo: (householdId: String, photoId: String)) {
        Task {
            if let message = await model.deletePhoto(householdId: photo.householdId, photoId: photo.photoId) {
                form = form.withMessage(message)
            }
        }
    }
}

/// "Send": on only with a photo and a home chosen; while sending, a spinner and "Sending..."
/// on the pill itself.
private struct SendPill: View {
    let form: SendForm
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            if form.isSending {
                HStack(spacing: 10) {
                    ProgressView()
                        .tint(Palette.warmIvory)
                        .accessibilityHidden(true)
                    Text(sendingLabel)
                        .letterFont(LetterType.labelLarge)
                        .foregroundStyle(Palette.warmIvory)
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity, minHeight: letterTouchTarget)
            } else {
                IconPillLabel(systemImage: "paperplane.fill", label: sendLabel, emphasized: true, fullWidth: true)
            }
        }
        .buttonStyle(iconPillStyle(emphasized: true))
        .disabled(!form.canSend && !form.isSending)
        .allowsHitTesting(!form.isSending)
    }
}

/// The home chips on the overview's send: each home's name on felt, the chosen ones in Deep
/// Indigo with a check. None is chosen at first.
private struct HomeChips: View {
    let targets: SendTargets
    let onToggle: (String) -> Void

    var body: some View {
        FlowLayout(spacing: 10) {
            ForEach(targets.homes) { home in
                let chosen = targets.chosen.contains(home.householdId)
                Button { onToggle(home.householdId) } label: {
                    IconPillLabel(systemImage: chosen ? "checkmark" : "house", label: home.label, emphasized: chosen)
                }
                .buttonStyle(iconPillStyle(emphasized: chosen))
                .accessibilityAddTraits(chosen ? .isSelected : [])
            }
        }
        .padding(.vertical, 4)
    }
}

/// The optional words sent with the photo (one line, with an "n/80" counter) and the
/// sender's name (remembered on this phone).
private struct PhotoNoteFields: View {
    let model: FamilyModel

    var body: some View {
        let draft = model.photoNote
        VStack(alignment: .leading, spacing: 8) {
            FeltTextField(
                label: photoNoteLabel,
                text: Binding(get: { draft.message }, set: model.photoMessageChanged),
                supporting: photoNoteCounter(draft.message),
                submitLabel: .next
            )
            FeltTextField(
                label: senderNameLabel,
                text: Binding(get: { draft.name }, set: model.photoNameChanged),
                capitalization: .words,
                contentType: .givenName
            )
        }
    }
}

private struct RemovePhotoDialog: View {
    let onRemove: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        FeltDialog(
            title: "Remove this photo?",
            actions: [FeltDialogAction(label: "Keep", action: onDismiss), FeltDialogAction(label: removeLabel, main: true, action: onRemove)],
            onDismiss: onDismiss
        ) {
            DialogBody(text: "It will no longer appear on the home frame.")
        }
    }
}
