import FamilyCore
import SwiftUI

let photoViewerLabel = "The photo you sent, shown large"

/// A photo the family sent, large on its own screen (Android `PhotoViewerScreen`, from the
/// frame on TODAY): the whole photo fitted on the paper ground, pinch to zoom up to 4x and
/// drag while zoomed. A tap on the photo or the round Back button returns to TODAY. Photos
/// are at most 1280 px, so the screen's long edge is their full size.
struct PhotoViewerScreen: View {
    let photo: SentPhoto
    let onClose: () -> Void

    @State private var image: UIImage?
    @Environment(\.displayScale) private var displayScale

    var body: some View {
        ZoomableImageViewer(image: image, label: photoViewerLabel, onClose: onClose) { EmptyView() }
            .task(id: photo.id) {
                image = await DecodedImages.image(id: photo.id, data: photo.jpeg, maxPixel: maxPhotoEdgePx)
            }
    }
}

/// A picture fitted whole on the paper ground with pinch zoom (1x to 4x, `PhotoZoom`) and
/// drag while zoomed; a tap or the round Back button closes it. `corner` is drawn in the
/// bottom-trailing corner (F2: the silver "ON CLOUD" patch on Ano's picture). Reusable for
/// F2's `PictureViewer`.
struct ZoomableImageViewer<Corner: View>: View {
    let image: UIImage?
    let label: String
    let onClose: () -> Void
    @ViewBuilder let corner: Corner

    @State private var zoom = PhotoZoom()
    @State private var settled = PhotoZoom()

    var body: some View {
        ZStack(alignment: .topLeading) {
            Palette.warmIvory.ignoresSafeArea()
            GeometryReader { geometry in
                if let image {
                    let fitted = fittedSize(
                        photoWidth: Int(image.size.width * image.scale), photoHeight: Int(image.size.height * image.scale),
                        viewWidth: geometry.size.width, viewHeight: geometry.size.height
                    )
                    Image(uiImage: image)
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                        .frame(width: geometry.size.width, height: geometry.size.height)
                        .scaleEffect(zoom.scale)
                        .offset(x: zoom.offsetX, y: zoom.offsetY)
                        .contentShape(Rectangle())
                        .gesture(gestures(fitted: fitted, view: geometry.size))
                        .onTapGesture(perform: onClose)
                        .accessibilityElement()
                        .accessibilityLabel(label)
                        .accessibilityAddTraits(.isImage)
                        .accessibilityAction(named: "Close", onClose)
                } else {
                    ProgressView().tint(Palette.softSilver)
                        .frame(width: geometry.size.width, height: geometry.size.height)
                }
            }
            .clipped()
            corner
                .padding(16)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                .allowsHitTesting(false)
            LetterIconButton(systemImage: "arrow.left", label: backLabel, action: onClose)
                .padding(8)
        }
    }

    private func gestures(fitted: FittedSize, view: CGSize) -> some Gesture {
        let pinch = MagnifyGesture()
            .onChanged { value in
                zoom = settled.transformed(zoom: value.magnification, panX: 0, panY: 0, fitted: fitted, viewWidth: view.width, viewHeight: view.height)
            }
            .onEnded { _ in settled = zoom }
        let pan = DragGesture(minimumDistance: 10)
            .onChanged { value in
                guard settled.scale > 1 else { return }
                zoom = settled.transformed(zoom: 1, panX: value.translation.width, panY: value.translation.height, fitted: fitted, viewWidth: view.width, viewHeight: view.height)
            }
            .onEnded { _ in settled = zoom }
        return pinch.simultaneously(with: pan)
    }
}
