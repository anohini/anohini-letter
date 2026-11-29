import FamilyCore
import PhotosUI
import SwiftUI

let sendPhotoLabel = "Send a photo"
let photoIntroText = "Sent resized, without location data."
let photoNoteLabel = "A few words"
let senderNameLabel = "Your name"

/// The second screen behind "Send" (Android `SendScreen` + `PhotoSection`): from the
/// overview, home chips to choose one or several homes; a few optional words and the
/// sender's name, "Send a photo" with the system photo picker (images only, up to five),
/// progress and the result, then the photos sent lately to the chosen home (long-press to
/// remove). The round Back button returns.
struct SendScreen: View {
    let model: FamilyModel
    let onBack: () -> Void

    @State private var targets: SendTargets
    @State private var picked: [PhotosPickerItem] = []
    @State private var removing: (householdId: String, photoId: String)?

    init(model: FamilyModel, initialTargets: SendTargets, onBack: @escaping () -> Void) {
        self.model = model
        self.onBack = onBack
        _targets = State(initialValue: initialTargets)
    }

    var body: some View {
        let current = targets.within(model.homes)
        let photosHome = current.photosHomeId.flatMap(model.feed(for:))
        ZStack {
            PaperBackground {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        LetterIconButton(systemImage: "arrow.left", label: backLabel, action: onBack)
                            .padding(.leading, -4)
                        if current.showsChips {
                            HomeChips(targets: current) { targets = targets.toggling($0) }
                        }
                        LetterFeltCard(spacing: 12) {
                            PhotoNoteFields(model: model)
                            picker(current)
                            SendStatus(state: model.photoSend)
                            QuietText(text: photoIntroText)
                            if let photosHome, !photosHome.state.photos.isEmpty {
                                SentPhotoStrip(photos: photosHome.state.photos) { photoId in
                                    removing = (photosHome.householdId, photoId)
                                }
                            }
                        }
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
                    model.deletePhoto(householdId: removing.householdId, photoId: removing.photoId)
                }, onDismiss: { self.removing = nil })
            }
        }
        .onAppear { current.homes.forEach { model.feed(for: $0.householdId)?.startPhotos() } }
        .onChange(of: picked) { _, items in send(items, to: current) }
    }

    private func picker(_ current: SendTargets) -> some View {
        PhotosPicker(selection: $picked, maxSelectionCount: maxPhotosPerSend, matching: .images, photoLibrary: .shared()) {
            IconPillLabel(systemImage: "paperplane.fill", label: sendPhotoLabel, emphasized: true, fullWidth: true)
        }
        .buttonStyle(iconPillStyle(emphasized: true))
        .disabled(model.photoSend.isSending || !current.canSend)
    }

    private func send(_ items: [PhotosPickerItem], to current: SendTargets) {
        guard !items.isEmpty else { return }
        picked = []
        let photos = items.map { item in
            PickedPhoto {
                guard let data = try await item.loadTransferable(type: Data.self) else { throw PhotoError.unreadable }
                return data
            }
        }
        model.sendPhotos(photos, to: current)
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

/// The optional words sent with the next photos (one line, with an "n/80" counter) and the
/// sender's name (remembered on this phone).
private struct PhotoNoteFields: View {
    let model: FamilyModel

    var body: some View {
        let draft = model.photoNote
        let sending = model.photoSend.isSending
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
        .disabled(sending)
    }
}

private struct SendStatus: View {
    let state: PhotoSendState

    var body: some View {
        if state.isSending {
            QuietText(text: state.progressText)
            ProgressView(value: state.fraction)
                .tint(Palette.warmGold)
                .background(Capsule().fill(Palette.softSilver))
        } else if let message = state.message {
            Text(message).letterFont(LetterType.bodyMedium).foregroundStyle(Palette.ink)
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
