import FamilyCore
import SwiftUI

let letterPictureLabel = "Ano's picture of the day"
let letterPictureDrawingLabel = "Ano is drawing a picture of the day"
let letterPictureOpenLabel = "Show large"

/// Ano's picture of today's letter on a home's card: cropped to the card (16:10) on white
/// paper, with its small silver "ON CLOUD" patch (pictures are drawn in the cloud).
struct CardPicture: View {
    let illustration: Illustration

    var body: some View {
        Color.clear
            .aspectRatio(16.0 / 10.0, contentMode: .fit)
            .overlay {
                PictureImage(jpeg: illustration.jpeg, maxPixel: sceneEdgePx, contentMode: .fill)
            }
            .overlay(alignment: .bottomTrailing) {
                CloudPicturePatch(width: patchWidth(height: 15)).padding(8)
            }
            .background(Palette.paperRaised)
            .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
            .shade(.paper)
            .accessibilityHidden(true)
    }
}

/// Ano's picture above a letter's text on a detail: in a thin ivory border on the paper,
/// the silver patch in its corner; a tap opens it large. While this phone draws it, the
/// paper waits with the cloud's progress ring.
struct LetterFigure: View {
    let picture: LetterPicture

    @State private var enlarged: Illustration?

    var body: some View {
        Group {
            switch picture {
            case let .shown(illustration):
                Button { enlarged = illustration } label: {
                    figure { PictureImage(jpeg: illustration.jpeg, maxPixel: sceneEdgePx, contentMode: .fill) }
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(letterPictureLabel)
                .accessibilityHint(letterPictureOpenLabel)
            case .drawing:
                figure { ProgressView().tint(Palette.thread(.inCloud)) }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(letterPictureDrawingLabel)
            }
        }
        .fullScreenCover(item: $enlarged) { illustration in
            PictureViewer(illustration: illustration) { enlarged = nil }
        }
    }

    private func figure<Inside: View>(@ViewBuilder _ inside: () -> Inside) -> some View {
        Color.clear
            .aspectRatio(5.0 / 3.0, contentMode: .fit)
            .overlay { inside() }
            .overlay(alignment: .bottomTrailing) {
                CloudPicturePatch(width: patchWidth(height: 18)).padding(8)
            }
            .background(Palette.paperRaised)
            .clipShape(RoundedRectangle(cornerRadius: 3, style: .continuous))
            .padding(6)
            .background(Palette.warmIvory)
            .clipShape(RoundedRectangle(cornerRadius: 6, style: .continuous))
            .shade(.paper)
    }
}

/// A person's portrait (or face photo) in a circle on white paper (the people in a home's settings).
struct PortraitAvatar: View {
    let jpeg: Data
    let size: CGFloat

    var body: some View {
        PictureImage(jpeg: jpeg, maxPixel: portraitEdgePx / 2, contentMode: .fill)
            .frame(width: size, height: size)
            .background(Palette.paperRaised)
            .clipShape(Circle())
            .accessibilityHidden(true)
    }
}

/// A route patch's width for `height` (the art is 640 x 220).
func patchWidth(height: CGFloat) -> CGFloat {
    height * CGFloat(patchSourceWidth / patchSourceHeight)
}
