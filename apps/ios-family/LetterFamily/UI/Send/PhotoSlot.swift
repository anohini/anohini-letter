import FamilyCore
import PhotosUI
import SwiftUI

let choosePhotoLabel = "Choose a photo"
let changePhotoLabel = "Change"
let clearPhotoLabel = "Remove this photo"
let chosenPhotoLabel = "The photo you chose"
let preparingPhotoLabel = "Getting the photo ready"

private let slotWidth: CGFloat = 310
private let photoMaxHeight: CGFloat = 300

/// The photo on Send, in a Deep Indigo felt frame: empty, "Choose a photo" (the system
/// picker, one image); while a picked photo is read and resized, a quiet spinner; then the
/// photo whole, with a round cross at the top corner and a "Change" pill under its edge.
/// Nothing here sends anything.
struct PhotoSlot: View {
    let form: SendForm
    let onPicked: (PhotosPickerItem) -> Void
    let onClear: () -> Void

    @State private var selection: PhotosPickerItem?

    var body: some View {
        Group {
            if form.isPreparing {
                framed { EmptyPaper { ProgressView().tint(Palette.warmGold) } }
                    .accessibilityElement()
                    .accessibilityLabel(preparingPhotoLabel)
            } else if let chosen = form.photo {
                framed { ChosenPhotoView(chosen: chosen) }
                    .overlay(alignment: .topTrailing) {
                        Button(action: onClear) {
                            Image(systemName: "xmark")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(Palette.ink)
                                .frame(width: letterTouchSize, height: letterTouchSize)
                                .background(Circle().fill(Palette.paperRaised))
                                .shade(.patch)
                        }
                        .buttonStyle(PressStyle())
                        .accessibilityLabel(clearPhotoLabel)
                        .offset(x: 10, y: -10)
                    }
                    .overlay(alignment: .bottom) {
                        PhotosPicker(selection: $selection, matching: .images, photoLibrary: .shared()) {
                            ChangePill()
                        }
                        .buttonStyle(PressStyle())
                        .accessibilityLabel("Change photo")
                        .offset(y: 18)
                    }
            } else {
                PhotosPicker(selection: $selection, matching: .images, photoLibrary: .shared()) {
                    EmptySlot()
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(choosePhotoLabel)
            }
        }
        .frame(maxWidth: .infinity)
        .disabled(form.isSending)
        .onChange(of: selection) { _, item in
            guard let item else { return }
            selection = nil
            onPicked(item)
        }
    }

    private func framed<Inside: View>(@ViewBuilder _ inside: () -> Inside) -> some View {
        inside().inPhotoFrame()
    }
}

extension View {
    /// In the Deep Indigo felt frame of a photo on Send.
    fileprivate func inPhotoFrame() -> some View {
        clipShape(RoundedRectangle(cornerRadius: 3))
            .padding(11)
            .felted(.indigo, radius: 10, shade: .button)
            .frame(maxWidth: slotWidth)
    }
}

/// "Change" on a paper pill, under the photo's edge.
private struct ChangePill: View {
    var body: some View {
        Text(changePhotoLabel)
            .letterFont(FeltType.smallButton)
            .foregroundStyle(Palette.ink)
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
            .background(Capsule().fill(Palette.paperRaised))
            .shade(.patch)
    }
}

/// The empty frame: "Choose a photo" on paper.
private struct EmptySlot: View {
    var body: some View {
        EmptyPaper {
            VStack(spacing: 10) {
                Image(systemName: "photo.badge.plus")
                    .font(.system(size: 30, weight: .regular))
                    .foregroundStyle(Palette.warmGold)
                Text(choosePhotoLabel)
                    .letterFont(FeltType.pill)
                    .foregroundStyle(Palette.ink)
            }
        }
        .inPhotoFrame()
    }
}

/// Paper inside the frame, 4:3, with something in the middle.
private struct EmptyPaper<Inside: View>: View {
    @ViewBuilder let inside: Inside

    var body: some View {
        Palette.paperRaised
            .aspectRatio(4.0 / 3.0, contentMode: .fit)
            .overlay { inside }
    }
}

/// The chosen photo whole; decoded only for this view (never cached).
private struct ChosenPhotoView: View {
    let chosen: ChosenPhoto

    @Environment(\.displayScale) private var displayScale

    var body: some View {
        let photo = chosen.photo
        let ratio = CGFloat(max(photo.width, 1)) / CGFloat(max(photo.height, 1))
        DecodedImage(
            id: chosen.id, data: photo.jpeg, maxPixel: Int(photoMaxHeight * displayScale),
            contentMode: .fit, cached: false
        ) { Palette.softSilver }
            .aspectRatio(ratio, contentMode: .fit)
            .frame(maxHeight: photoMaxHeight)
            .accessibilityElement()
            .accessibilityLabel(chosenPhotoLabel)
            .accessibilityAddTraits(.isImage)
    }
}
