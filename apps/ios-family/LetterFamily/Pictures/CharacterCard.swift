import FamilyCore
import PhotosUI
import SwiftUI

let pictureEntryLabel = "Picture"
let pickPhotoLabel = "Pick a photo"
let useCharacterLabel = "Use"
let tryAgainLabel = "Try again"
let cancelLabel = "Cancel"
let changeCharacterLabel = "Change"
let removeCharacterLabel = "Remove"
let drawingText = "Drawing..."
let savingText = "Keeping it..."
let characterLabel = "The picture character"

private let thumbSize: CGFloat = 72
private let proposalSize: CGFloat = 176
private let thumbBorder: CGFloat = 6
private let thumbCorner: CGFloat = 14
private let thumbElevation: CGFloat = 2
private let rowGap: CGFloat = 12

/// The picture character, in the "All notes" fold, made once (docs/experience.md section 7):
/// "Picture" opens the consent line; once it is ticked, one photo from the system picker is
/// sent to the cloud and the drawn character is shown for Use / Try again / Cancel. Only the
/// character the family uses is kept; the photo is not. Once there is one, it stands here
/// small, with Change and Remove. The silver patch: it is drawn in the cloud.
/// Android: `CharacterCard.kt`.
struct CharacterCard: View {
    let model: PictureModel

    var body: some View {
        let state = model.state
        LetterFeltCard(stitchColor: cloudMade(state) ? Palette.thread(.inCloud) : Palette.warmGold, spacing: rowGap) {
            switch state.maker {
            case .idle(let message):
                IdleStep(character: state.character, message: message, model: model)
            case .asking(let agreed, let message):
                ConsentStep(agreed: agreed, message: message, model: model)
            case .drawing:
                WaitingStep(text: drawingText, onCancel: model.cancelMaker)
            case .proposed(let jpeg, let message):
                ProposalStep(jpeg: jpeg, message: message, model: model)
            case .saving:
                WaitingStep(text: savingText, onCancel: nil)
            }
        }
    }

    /// The card is stitched in the cloud's thread once a cloud-drawn character is on it.
    private func cloudMade(_ state: PictureUiState) -> Bool {
        switch state.maker {
        case .idle: state.character != nil
        case .proposed: true
        default: false
        }
    }
}

private struct IdleStep: View {
    let character: CharacterImage?
    let message: String?
    let model: PictureModel

    var body: some View {
        if let message { BodyText(text: message) }
        if let character {
            WithCloudPatch { CharacterThumb(jpeg: character.jpeg, size: thumbSize) }
            PillFlowLayout(spacing: rowGap) {
                LetterIconPill(systemImage: "face.smiling", label: changeCharacterLabel, action: model.openMaker)
                LetterIconPill(systemImage: "trash", label: removeCharacterLabel, action: model.removeCharacter)
            }
        } else {
            WithCloudPatch {
                LetterIconPill(systemImage: "face.smiling", label: pictureEntryLabel, action: model.openMaker)
            }
        }
    }
}

private struct ConsentStep: View {
    let agreed: Bool
    let message: String?
    let model: PictureModel

    var body: some View {
        Button { model.changeConsent(!agreed) } label: {
            HStack(alignment: .center, spacing: rowGap) {
                Image(systemName: agreed ? "checkmark.square.fill" : "square")
                    .font(.system(size: 22, weight: .semibold))
                    .foregroundStyle(agreed ? Palette.deepIndigo : Palette.inkQuiet)
                    .accessibilityHidden(true)
                BodyText(text: characterConsentText)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .frame(minHeight: letterTouchTarget)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(characterConsentText)
        .accessibilityValue(agreed ? "Checked" : "Not checked")
        .accessibilityAddTraits(.isToggle)
        QuietText(text: characterPhotoText)
        if let message { BodyText(text: message) }
        PillFlowLayout(spacing: rowGap) {
            PhotoPill(label: pickPhotoLabel, systemImage: "person.crop.square", emphasized: true, model: model)
                .disabled(!agreed)
            LetterIconPill(systemImage: "xmark", label: cancelLabel, action: model.cancelMaker)
        }
        HStack {
            Spacer()
            CloudPicturePatch()
        }
    }
}

private struct ProposalStep: View {
    let jpeg: Data
    let message: String?
    let model: PictureModel

    var body: some View {
        HStack {
            Spacer()
            ZStack(alignment: .bottomTrailing) {
                CharacterThumb(jpeg: jpeg, size: proposalSize)
                CloudPicturePatch().padding(thumbBorder / 2)
            }
            Spacer()
        }
        if let message { BodyText(text: message) }
        PillFlowLayout(spacing: rowGap) {
            LetterIconPill(systemImage: "checkmark", label: useCharacterLabel, emphasized: true, action: model.useCharacter)
            PhotoPill(label: tryAgainLabel, systemImage: "arrow.clockwise", emphasized: false, model: model)
            LetterIconPill(systemImage: "xmark", label: cancelLabel, action: model.cancelMaker)
        }
    }
}

private struct WaitingStep: View {
    let text: String
    let onCancel: (() -> Void)?

    var body: some View {
        WithCloudPatch {
            HStack(spacing: rowGap) {
                ProgressView().tint(Palette.thread(.inCloud))
                QuietText(text: text)
            }
        }
        if let onCancel {
            LetterIconPill(systemImage: "xmark", label: cancelLabel, action: onCancel)
        }
    }
}

/// An icon pill that opens the system photo picker for one image; the picked photo goes to
/// the maker once and the selection is cleared (the photo is not kept).
private struct PhotoPill: View {
    let label: String
    let systemImage: String
    let emphasized: Bool
    let model: PictureModel

    @State private var selection: PhotosPickerItem?

    var body: some View {
        PhotosPicker(selection: $selection, matching: .images) {
            IconPillLabel(systemImage: systemImage, label: label, emphasized: emphasized)
        }
        .buttonStyle(iconPillStyle(emphasized: emphasized))
        .onChange(of: selection) { _, item in
            guard let item else { return }
            selection = nil
            model.pickPhoto(PickedPhoto(load: {
                guard let data = try await item.loadTransferable(type: Data.self) else { throw PhotoError.unreadable }
                return data
            }))
        }
    }
}

/// `content` at the start, the silver patch at the end of the row.
private struct WithCloudPatch<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        HStack(alignment: .center) {
            content
            Spacer(minLength: rowGap)
            CloudPicturePatch()
        }
    }
}

/// The character on white paper in a small felt frame.
private struct CharacterThumb: View {
    let jpeg: Data
    let size: CGFloat

    var body: some View {
        FeltPatch(felt: .ivoryLight, shape: FeltShape(cornerRadius: thumbCorner), elevation: thumbElevation) {
            ZStack {
                Palette.paperRaised
                PictureImage(jpeg: jpeg, maxPixel: characterEdgePx)
            }
            .frame(width: size, height: size)
            .clipShape(RoundedRectangle(cornerRadius: thumbCorner - thumbBorder, style: .circular))
            .padding(thumbBorder)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(characterLabel)
    }
}

private struct BodyText: View {
    let text: String

    var body: some View {
        Text(text).letterFont(LetterType.bodyMedium).foregroundStyle(Palette.ink)
    }
}
