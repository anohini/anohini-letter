import FamilyCore
import SwiftUI

let letterPictureLabel = "Ano's picture of the day"
let letterPictureDrawingLabel = "Ano is drawing a picture of the day"
let letterPictureOpenLabel = "Show large"

/// A small sheet of paper on the letter: the ivory felt around plenty of white paper.
private let frameCorner: CGFloat = 14
private let frameBorder: CGFloat = 8
private let frameElevation: CGFloat = 2
private let pictureAspect: CGFloat = 4.0 / 3.0
private let patchInset: CGFloat = 4

/// Ano's picture of the day above the letter's text: a 4:3 drawing on paper in a felt
/// frame, the silver "ON CLOUD" patch sewn on its corner (pictures are drawn in the cloud).
/// A tap opens it large (`PictureViewer`). While this phone is drawing it, the paper is
/// empty with the cloud's progress ring. Android: `LetterPictureFrame.kt`.
struct LetterPictureFrame: View {
    let picture: LetterPicture

    @State private var enlarged: Illustration?

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            switch picture {
            case .shown(let illustration):
                Button { enlarged = illustration } label: { sheet }
                    .buttonStyle(.plain)
                    .accessibilityLabel(letterPictureLabel)
                    .accessibilityHint(letterPictureOpenLabel)
            case .drawing:
                sheet
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(letterPictureDrawingLabel)
            }
            CloudPicturePatch().padding(patchInset)
        }
        .frame(maxWidth: .infinity)
        .fullScreenCover(item: $enlarged) { illustration in
            PictureViewer(illustration: illustration) { enlarged = nil }
        }
    }

    private var sheet: some View {
        FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: frameCorner), elevation: frameElevation) {
            ZStack {
                Palette.paperRaised
                switch picture {
                case .shown(let illustration):
                    PictureImage(jpeg: illustration.jpeg, maxPixel: sceneEdgePx, contentMode: .fill)
                case .drawing:
                    ProgressView().tint(Palette.thread(.inCloud))
                }
            }
            .frame(maxWidth: .infinity)
            .aspectRatio(pictureAspect, contentMode: .fit)
            .clipShape(RoundedRectangle(cornerRadius: frameCorner - frameBorder, style: .circular))
            .padding(frameBorder)
        }
    }
}

/// The small picture on a home's overview card (the core app frames it, 72 pt square).
struct LetterPictureThumbnail: View {
    let illustration: Illustration

    var body: some View {
        PictureImage(jpeg: illustration.jpeg, maxPixel: characterEdgePx / 2, contentMode: .fill)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(letterPictureLabel)
    }
}
