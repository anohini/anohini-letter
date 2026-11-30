import FamilyCore
import PhotosUI
import SwiftUI

let chosenFaceLabel = "The photo of the person"
let noFaceYetLabel = "No photo yet"

/// "Add a person to Mom's home" (board F1), in a felt sheet: the name; the photo taken or
/// chosen, in a gold-stitched frame; "Take a photo" (the phone's camera) and "Choose a photo"
/// (the system picker); the consent line; and the gold "Send and draw Ken", on once there is
/// a name and a photo. The photo is resized right away and held in memory only until it is
/// sent or this sheet closes. After the send the person's card follows (`onAdded`), with
/// their portrait being drawn.
struct AddPersonScreen: View {
    let home: Home
    let pictures: any PictureSource
    let onAdded: (String) -> Void

    @State private var form = AddPersonForm()
    @State private var library: PhotosPickerItem?
    @State private var showsCamera = false
    @FocusState private var nameFocused: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text(addPersonTitle(home.label))
                    .letterFont(FeltType.title)
                    .foregroundStyle(Palette.ink)
                    .accessibilityAddTraits(.isHeader)
                    .padding(.top, 24)
                NameField(name: Binding(get: { form.name }, set: { form = form.withName($0) }), focus: $nameFocused)
                    .disabled(form.isSending)
                FacePreview(form: form)
                    .frame(maxWidth: .infinity)
                photoButtons
                Text(addPersonConsentText(home.label))
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.inkQuiet)
                    .fixedSize(horizontal: false, vertical: true)
                if let message = form.message {
                    Text(message)
                        .letterFont(FeltType.quiet)
                        .foregroundStyle(Palette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 16)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom) {
            HStack {
                Spacer()
                Button(action: send) {
                    GoldPillLabel(label: form.sendLabel, busy: form.isSending)
                }
                .buttonStyle(PressStyle())
                .disabled(!form.canSend && !form.isSending)
                .allowsHitTesting(!form.isSending)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 8)
        }
        .interactiveDismissDisabled(form.isSending)
        .onChange(of: library) { _, item in
            guard let item else { return }
            library = nil
            prepare(PickedPhoto {
                guard let data = try await item.loadTransferable(type: Data.self) else { throw PhotoError.unreadable }
                return data
            })
        }
        .fullScreenCover(isPresented: $showsCamera) {
            CameraPicker { data in
                showsCamera = false
                guard let data else { return }
                prepare(PickedPhoto { data })
            }
            .ignoresSafeArea()
        }
    }

    private var photoButtons: some View {
        HStack(spacing: 10) {
            Button {
                nameFocused = false
                showsCamera = true
            } label: {
                LightPillLabel(label: takePhotoLabel)
            }
            .buttonStyle(PressStyle())
            .disabled(!CameraPicker.isAvailable)
            PhotosPicker(selection: $library, matching: .images, photoLibrary: .shared()) {
                LightPillLabel(label: choosePersonPhotoLabel)
            }
            .buttonStyle(PressStyle())
        }
        .frame(maxWidth: .infinity)
        .disabled(form.isSending)
    }

    /// Reads and resizes the photo right away (in memory only); nothing is uploaded.
    private func prepare(_ photo: PickedPhoto) {
        let picking = form.picking()
        guard picking.pick != form.pick else { return }
        form = picking
        Task {
            let preparation = await prepareFacePhoto(photo)
            form = form.prepared(preparation, pick: picking.pick, id: UUID().uuidString)
        }
    }

    private func send() {
        guard form.canSend, let chosen = form.photo else { return }
        nameFocused = false
        form = form.sending()
        let name = form.name
        Task {
            let outcome = await pictures.addPerson(name: name, face: chosen.photo)
            if case let .added(person) = outcome {
                onAdded(person.id)
            } else {
                form = form.notAdded(outcome, home: home.label)
            }
        }
    }
}

/// "Name" over a paper field (the person's name as typed; letters, spaces, hyphens).
private struct NameField: View {
    @Binding var name: String
    var focus: FocusState<Bool>.Binding

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(personNameLabel)
                .letterFont(FeltType.fieldLabel)
                .foregroundStyle(Palette.ink)
                .accessibilityHidden(true)
            TextField("", text: $name)
                .letterFont(FeltType.nameField)
                .foregroundStyle(Palette.ink)
                .tint(Palette.ink)
                .textInputAutocapitalization(.words)
                .autocorrectionDisabled()
                .textContentType(.givenName)
                .submitLabel(.done)
                .focused(focus)
                .padding(.horizontal, 14)
                .padding(.vertical, 12)
                .paperField(radius: 12, focused: focus.wrappedValue)
                .accessibilityLabel(personNameLabel)
        }
    }
}

/// The photo taken or chosen, whole, in a gold-stitched frame; a quiet spinner while it is
/// read and resized; an empty frame before there is one.
private struct FacePreview: View {
    let form: AddPersonForm

    var body: some View {
        RoundedRectangle(cornerRadius: 18, style: .continuous)
            .fill(Palette.paperRaised)
            .frame(width: 220, height: 260)
            .overlay {
                if let chosen = form.photo {
                    DecodedImage(id: chosen.id, data: chosen.photo.jpeg, maxPixel: faceEdgePx, contentMode: .fill, cached: false) {
                        Palette.softSilver
                    }
                    .frame(width: 220, height: 260)
                    .accessibilityElement()
                    .accessibilityLabel(chosenFaceLabel)
                    .accessibilityAddTraits(.isImage)
                } else if !form.isPreparing {
                    Image(systemName: "person.crop.rectangle")
                        .font(.system(size: 48, weight: .light))
                        .foregroundStyle(Palette.inkMuted)
                        .accessibilityLabel(noFaceYetLabel)
                }
            }
            .overlay {
                if form.isPreparing {
                    ZStack {
                        Palette.paperRaised.opacity(0.6)
                        ProgressView().tint(Palette.warmGold)
                    }
                    .accessibilityLabel(preparingPhotoLabel)
                }
            }
            .overlay {
                StitchOutline(radius: 18, stitch: Stitch(color: Palette.warmGold.opacity(0.9), inset: 4.5))
            }
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .shade(.paper)
    }
}
