import FamilyCore
import PhotosUI
import SwiftUI

let choosePhotoLabel = "Choose a photo"
let changePhotoLabel = "Change"
let clearPhotoLabel = "Clear photo"
let chosenPhotoLabel = "The photo you chose"
let preparingPhotoLabel = "Getting the photo ready"

private let slotHeight: CGFloat = 168
private let previewMaxHeight: CGFloat = 320
private let paperShape = FeltShape(cornerRadius: 16)

/// The first step of sending: "Choose a photo" (the system picker, one image) on an empty
/// felt paper slot; then the chosen photo whole on the felt paper, rounded, with a small
/// "Change" pill and a cross to clear it. While a picked photo is read and resized the slot
/// shows a quiet spinner. Nothing here sends anything.
struct PhotoChoice: View {
    let form: SendForm
    let onPicked: (PhotosPickerItem) -> Void
    let onClear: () -> Void

    @State private var selection: PhotosPickerItem?

    var body: some View {
        Group {
            if form.isPreparing {
                PreparingSlot()
            } else if let chosen = form.photo {
                ChosenPhotoPaper(chosen: chosen, onClear: onClear) {
                    PhotosPicker(selection: $selection, matching: .images, photoLibrary: .shared()) {
                        IconPillLabel(systemImage: "arrow.triangle.2.circlepath", label: changePhotoLabel)
                    }
                    .buttonStyle(iconPillStyle(emphasized: false))
                    .accessibilityLabel("Change photo")
                }
            } else {
                PhotosPicker(selection: $selection, matching: .images, photoLibrary: .shared()) {
                    EmptySlotLabel()
                }
                .buttonStyle(FeltButtonStyle(felt: .ivoryLight, shape: paperShape, elevation: 2, stitched: true))
            }
        }
        .disabled(form.isSending)
        .onChange(of: selection) { _, item in
            guard let item else { return }
            selection = nil
            onPicked(item)
        }
    }
}

/// The empty slot's inside: a photo icon and "Choose a photo".
private struct EmptySlotLabel: View {
    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: "photo.badge.plus")
                .font(.system(size: 30, weight: .regular))
                .foregroundStyle(Palette.warmGold)
                .accessibilityHidden(true)
            Text(choosePhotoLabel)
                .letterFont(LetterType.labelLarge)
                .foregroundStyle(Palette.ink)
        }
        .frame(maxWidth: .infinity, minHeight: slotHeight)
    }
}

private struct PreparingSlot: View {
    var body: some View {
        FeltPatch(felt: .ivoryLight, shape: paperShape, elevation: 2, stitched: true) {
            ProgressView()
                .tint(Palette.warmGold)
                .frame(maxWidth: .infinity, minHeight: slotHeight)
        }
        .accessibilityElement()
        .accessibilityLabel(preparingPhotoLabel)
    }
}

/// The chosen photo fitted whole on the felt paper, its corners rounded; the cross at the
/// top end, `change` at the bottom end. Decoded only for this view (never cached).
private struct ChosenPhotoPaper<Change: View>: View {
    let chosen: ChosenPhoto
    let onClear: () -> Void
    @ViewBuilder let change: Change

    @Environment(\.displayScale) private var displayScale

    var body: some View {
        let photo = chosen.photo
        let ratio = CGFloat(max(photo.width, 1)) / CGFloat(max(photo.height, 1))
        FeltPatch(felt: .ivoryLight, shape: paperShape, elevation: 2) {
            DecodedImage(
                id: chosen.id, data: photo.jpeg, maxPixel: Int(previewMaxHeight * displayScale),
                contentMode: .fit, cached: false
            ) { Palette.softSilver }
                .aspectRatio(ratio, contentMode: .fit)
                .clipShape(RoundedRectangle(cornerRadius: 10))
                .accessibilityElement()
                .accessibilityLabel(chosenPhotoLabel)
                .accessibilityAddTraits(.isImage)
                .overlay(alignment: .topTrailing) {
                    LetterIconButton(systemImage: "xmark", label: clearPhotoLabel, action: onClear)
                }
                .overlay(alignment: .bottomTrailing) {
                    change.padding(6)
                }
                .frame(maxWidth: .infinity, maxHeight: previewMaxHeight)
                .padding(10)
        }
    }
}
