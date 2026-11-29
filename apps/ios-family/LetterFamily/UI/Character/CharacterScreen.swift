import FamilyCore
import PhotosUI
import SwiftUI

let laterLabel = "Later"
let useCharacterLabel = "Use this picture"
let tryAgainLabel = "Try another photo"
let cancelLabel = "Cancel"
let drawingText = "Ano is drawing..."
let savingText = "Keeping it..."

/// The picture character (after pairing, and from a home's settings), made once from one
/// photo with the person's OK (docs/experience.md section 7): an example of Ano's picture
/// (or the character she has), "Ano can draw Mom into each letter.", the consent line the
/// family ticks, "The photo is used once and not kept.", the gold "Choose a photo of Mom"
/// (the system picker, one image) and "Later". The photo goes once to the cloud; the drawn
/// character is shown for "Use this picture" / "Try another photo" / "Cancel", and only the
/// one used is kept. The silver patch: it is drawn in the cloud.
struct CharacterScreen: View {
    let home: Home
    let pictures: any PictureSource
    let onDone: () -> Void

    var body: some View {
        let state = pictures.state
        ZStack {
            FeltFill(felt: .ivory).ignoresSafeArea()
            ScrollView {
                VStack(spacing: 22) {
                    CharacterFrame(maker: state.maker, character: state.character)
                        .padding(.top, 24)
                    Text(characterInviteText(home.label))
                        .letterFont(FeltType.prompt)
                        .foregroundStyle(Palette.ink)
                        .multilineTextAlignment(.center)
                    if case let .asking(agreed, _) = state.maker {
                        ConsentRow(name: home.label, agreed: agreed) { pictures.changeConsent(!agreed) }
                    }
                    if let message = makerMessage(state.maker) {
                        Text(message)
                            .letterFont(FeltType.consent)
                            .foregroundStyle(Palette.ink)
                            .multilineTextAlignment(.center)
                    }
                }
                .padding(.horizontal, 24)
                .padding(.bottom, 16)
            }
        }
        .safeAreaInset(edge: .bottom) {
            CharacterFoot(home: home, pictures: pictures, onDone: onDone)
                .padding(.horizontal, 24)
                .padding(.bottom, 4)
        }
        .onAppear { pictures.openMaker() }
        .onChange(of: state.maker) { old, new in
            // Kept: back to where the family came from.
            if case .saving = old, new == .idle() { onDone() }
        }
    }

    private func makerMessage(_ maker: CharacterMaker) -> String? {
        switch maker {
        case let .idle(message), let .asking(_, message), let .proposed(_, message): message
        case .drawing, .saving: nil
        }
    }
}

/// The paper at the top, tilted a little: the example of Ano's picture, the character she
/// has, the cloud drawing it, or its proposal.
private struct CharacterFrame: View {
    let maker: CharacterMaker
    let character: CharacterImage?

    var body: some View {
        Group {
            switch maker {
            case .drawing:
                paper {
                    VStack(spacing: 10) {
                        ProgressView().tint(Palette.thread(.inCloud))
                        Text(drawingText).letterFont(FeltType.quiet).foregroundStyle(Palette.inkQuiet)
                    }
                }
                .overlay(alignment: .bottomTrailing) { CloudPicturePatch(width: patchWidth(height: 18)).padding(16) }
            case let .proposed(jpeg, _), let .saving(jpeg):
                paper { PictureImage(jpeg: jpeg, maxPixel: characterEdgePx, contentMode: .fit) }
                    .overlay(alignment: .bottomTrailing) { CloudPicturePatch(width: patchWidth(height: 18)).padding(16) }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("The picture character Ano drew. \(pictureCloudLabel)")
            case .idle, .asking:
                if let character {
                    paper { PictureImage(jpeg: character.jpeg, maxPixel: characterEdgePx, contentMode: .fit) }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("The picture character now")
                } else {
                    paper { SketchView(sketch: ExampleSketch.teaByTheWindow) }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("An example of Ano's picture")
                }
            }
        }
        .rotationEffect(.degrees(-2))
    }

    private func paper<Inside: View>(@ViewBuilder _ inside: () -> Inside) -> some View {
        Color.white.opacity(0)
            .aspectRatio(5.0 / 3.0, contentMode: .fit)
            .overlay { inside() }
            .background(Palette.paperRaised)
            .clipShape(RoundedRectangle(cornerRadius: 4, style: .continuous))
            .padding(10)
            .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(Palette.paperRaised))
            .shade(Shade(y: 3, blur: 8, alpha: 0.28))
            .frame(maxWidth: 300)
    }
}

/// The consent line on paper with a Deep Indigo checkbox.
private struct ConsentRow: View {
    let name: String
    let agreed: Bool
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: agreed ? "checkmark.square.fill" : "square")
                    .font(.system(size: 24, weight: .regular))
                    .foregroundStyle(Palette.deepIndigo)
                    .padding(.top, 1)
                Text(characterConsentText(name))
                    .letterFont(FeltType.consent)
                    .foregroundStyle(Palette.ink)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Palette.paperRaised.opacity(0.75)))
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(characterConsentText(name))
        .accessibilityValue(agreed ? "Checked" : "Not checked")
        .accessibilityAddTraits(.isToggle)
    }
}

/// The foot: the promise and the gold button (the photo picker, or "Use this picture"),
/// then "Later" (or "Try another photo" and "Cancel"; or removing the character she has).
private struct CharacterFoot: View {
    let home: Home
    let pictures: any PictureSource
    let onDone: () -> Void

    var body: some View {
        let maker = pictures.state.maker
        VStack(spacing: 10) {
            switch maker {
            case .idle, .asking:
                Text(characterPhotoText)
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.inkQuiet)
                PhotoButton(pictures: pictures, label: choosePhotoOfLabel(home.label), gold: true)
                    .disabled(!maker.canPick)
                if pictures.state.character != nil {
                    QuietLink(label: "Remove \(home.label) from Ano's pictures", color: Palette.notice) {
                        pictures.removeCharacter()
                        onDone()
                    }
                }
                QuietLink(label: laterLabel) {
                    pictures.cancelMaker()
                    onDone()
                }
            case .drawing:
                QuietLink(label: cancelLabel, action: pictures.cancelMaker)
            case .proposed:
                GoldButton(label: useCharacterLabel, systemImage: "checkmark", action: pictures.useCharacter)
                PhotoButton(pictures: pictures, label: tryAgainLabel, gold: false)
                QuietLink(label: cancelLabel, action: pictures.cancelMaker)
            case .saving:
                GoldButtonLabel(label: savingText, busy: true)
            }
        }
    }
}

/// Opens the system photo picker for one image; the picked photo goes to the maker once and
/// the selection is cleared (the photo is not kept).
private struct PhotoButton: View {
    let pictures: any PictureSource
    let label: String
    /// The gold button; otherwise the light felt pill.
    let gold: Bool

    @State private var selection: PhotosPickerItem?

    var body: some View {
        PhotosPicker(selection: $selection, matching: .images) { [label, gold] in
            PhotoButtonLabel(label: label, gold: gold)
        }
        .buttonStyle(PressStyle())
            .onChange(of: selection) { _, item in
                guard let item else { return }
                selection = nil
                pictures.pickPhoto(PickedPhoto(load: {
                    guard let data = try await item.loadTransferable(type: Data.self) else { throw PhotoError.unreadable }
                    return data
                }))
            }
    }
}

/// The gold button, or the light felt pill ("Try another photo").
private struct PhotoButtonLabel: View {
    let label: String
    let gold: Bool

    var body: some View {
        if gold {
            GoldButtonLabel(label: label, systemImage: "photo")
        } else {
            Text(label)
                .letterFont(FeltType.pill)
                .foregroundStyle(Palette.ink)
                .frame(maxWidth: .infinity, minHeight: 52)
                .felted(.ivoryLight, radius: 26, stitch: .quiet(inset: 3.5), shade: .patch)
        }
    }
}

/// A quiet underlined link ("Later").
struct QuietLink: View {
    let label: String
    var color = Palette.inkQuiet
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .letterFont(FeltType.signature)
                .underline()
                .foregroundStyle(color)
                .padding(.horizontal, 16)
                .frame(minHeight: letterTouchSize)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
    }
}
