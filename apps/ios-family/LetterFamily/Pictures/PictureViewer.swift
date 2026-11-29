import FamilyCore
import SwiftUI

/// The patch in the viewer's corner: as large as a letter's.
private let viewerPatchWidth: CGFloat = 72

/// Ano's picture of a day, large over TODAY, the same way the frame's photo opens (the core
/// app's `ZoomableImageViewer`): the whole picture fitted on the paper ground, pinch to zoom
/// and drag while zoomed, the silver patch in the corner. A tap on the picture or the round
/// Back button closes it. Pictures are at most `sceneEdgePx`, so that is their full size.
/// Android: `PictureViewer.kt`.
struct PictureViewer: View {
    let illustration: Illustration
    let onClose: () -> Void

    @State private var image: UIImage?

    var body: some View {
        ZoomableImageViewer(image: image, label: letterPictureLabel, onClose: onClose) {
            CloudPicturePatch(width: viewerPatchWidth)
        }
        .task(id: illustration.day) {
            image = await decodedPicture(illustration.jpeg, maxPixel: sceneEdgePx)
        }
    }
}
