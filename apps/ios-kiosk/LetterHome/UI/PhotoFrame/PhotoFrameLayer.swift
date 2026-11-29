import KioskCore
import SwiftUI

private let crossfadeSeconds = 1.5
private let backdropBlur: CGFloat = 32

/// The idle photo frame (Android's `PhotoFrameLayer`): the family's photos, newest first,
/// crossfading every `slideIntervalMillis`. Draws nothing when there are no photos, so the
/// ground shows through. At night the photos are dimmed under the Deep Indigo veil. A photo
/// shaped like the screen fills it; any other shape is shown whole over a blurred copy of
/// itself (`photoFit`). These are photos the family sent on purpose; they never touch the
/// camera or the captioning pipeline.
struct PhotoFrameLayer: View {
    let photos: [HomePhoto]

    var body: some View {
        if !photos.isEmpty {
            GeometryReader { geometry in
                PhotoSlideshow(photos: photos, size: geometry.size)
            }
        }
    }
}

/// One decoded photo on screen.
private struct ShownPhoto: Equatable {
    let id: String
    let image: UIImage
}

private struct PhotoSlideshow: View {
    let photos: [HomePhoto]
    let size: CGSize

    @State private var currentId: String?
    @State private var knownIds: [String] = []
    @State private var shown: ShownPhoto?
    @Environment(\.brand) private var brand
    @Environment(\.displayScale) private var displayScale

    private var ids: [String] { photos.map(\.id) }

    var body: some View {
        ZStack {
            if let shown {
                FramedPhoto(image: shown.image, size: size, scale: displayScale)
                    .id(shown.id)
                    .transition(.opacity)
            }
            if brand.isNight {
                Palette.nightVeil
            }
        }
        .frame(width: size.width, height: size.height)
        .clipped()
        .animation(.easeInOut(duration: crossfadeSeconds), value: shown)
        .task(id: ids) { await runSlideshow() }
        .task(id: currentId) { await showCurrent() }
    }

    /// A new list puts its newest photo up at once; otherwise the slides move on every interval.
    private func runSlideshow() async {
        currentId = photoAfterListChange(previousIds: knownIds, newIds: ids, currentId: currentId)
        knownIds = ids
        while !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(slideIntervalMillis))
            guard !Task.isCancelled else { return }
            currentId = nextPhotoId(ids, after: currentId)
        }
    }

    /// Decodes the current photo off the main thread, downsampled for the frame.
    private func showCurrent() async {
        guard let photo = photos.first(where: { $0.id == currentId }), shown?.id != photo.id else { return }
        let width = Int(size.width * displayScale)
        let height = Int(size.height * displayScale)
        let jpeg = photo.jpeg
        let decoded = await Task.detached(priority: .utility) {
            decodeForFrame(jpeg, frameWidth: width, frameHeight: height).map { UIImage(cgImage: $0) }
        }.value
        guard let decoded, !Task.isCancelled else { return }
        shown = ShownPhoto(id: photo.id, image: decoded)
    }
}

/// The photo cropped to the frame, or whole over a blurred, cropped copy of itself.
private struct FramedPhoto: View {
    let image: UIImage
    let size: CGSize
    let scale: CGFloat

    var body: some View {
        let fit = photoFit(
            photoWidth: Int(image.size.width * image.scale),
            photoHeight: Int(image.size.height * image.scale),
            frameWidth: Int(size.width * scale),
            frameHeight: Int(size.height * scale)
        )
        ZStack {
            switch fit {
            case .crop:
                filled
            case .fitWithBackdrop:
                filled.blur(radius: backdropBlur, opaque: true)
                Image(uiImage: image).resizable().scaledToFit()
            }
        }
        .frame(width: size.width, height: size.height)
        .clipped()
        .accessibilityHidden(true)
    }

    private var filled: some View {
        Image(uiImage: image).resizable().scaledToFill().frame(width: size.width, height: size.height).clipped()
    }
}
