import KioskCore
import SwiftUI

/// VoiceOver: the wall frame while a photo hangs (owner, 2026-11-29).
let wallFramePhotoLabel = "Photo from the family, tap to see it large"
/// VoiceOver: the photo shown large, and its close button.
let largePhotoLabel = "Photo from the family, shown large"
let largePhotoCloseLabel = "Close the photo"

private let largePhotoBackdropBlur: CGFloat = 32

/// Decodes a wall photo whole for a screen of width x height pixels; nil if it cannot be.
typealias LargePhotoDecoder = @MainActor (_ photoId: String, _ width: Int, _ height: Int) async -> CGImage?

/// Now on the monotonic clock the large view's timeout runs on (ms).
func largePhotoNowMillis() -> Int64 {
    Int64(ProcessInfo.processInfo.systemUptime * 1_000)
}

/// The wall frame's area (`wallFrameArea` of the room's video on a screen of `screen`) while a
/// photo hangs (Android's `WallFrameTapArea`): a tap there shows the photo large. It takes the
/// tap, so debug builds do not caption on it and the menu stays shut. Put it in the room
/// screen's top-leading stack above the room and under the menu layer.
struct WallFrameTapArea: View {
    let screen: CGSize
    let onOpen: TapAction

    var body: some View {
        let area = wallFrameArea(video: roomVideoFrame(containerWidth: Double(screen.width), containerHeight: Double(screen.height)))
        Color.clear
            .frame(width: area.width, height: area.height)
            .contentShape(Rectangle())
            .onTapGesture { onOpen() }
            .accessibilityElement()
            .accessibilityLabel(wallFramePhotoLabel)
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { onOpen() }
            .padding(.leading, area.left)
            .padding(.top, area.top)
            .frame(width: screen.width, height: screen.height, alignment: .topLeading)
    }
}

/// The wall photo shown large over the whole room (Android's `LargeWallPhotoLayer`; the room
/// plays on underneath): the photo whole, fitted to the screen inside the safe area, over a
/// blurred copy of itself (as on the photo-frame screen), with the family's words under it on
/// the room's felt card (`RoomWordsCard`) when it has words. Two fingers or a double tap zoom
/// the photo within its own area (`ZoomablePhoto`); the words card stays as it is, never
/// covered. The round felt close button sits at the top right, where the room's menu button
/// is (`FeltCloseButton`: `largePhotoCloseLabel`); a single tap on the photo does not close
/// it, and neither does anything but the button and VoiceOver's escape. At night the photo
/// and its backdrop are veiled like the room's photos (the card and the button dim
/// themselves). A finger on the photo or the card holds the timeout (`onPress`) until the
/// last is lifted (`onRelease`). Family photos are shown, never described.
struct LargeWallPhotoLayer: View {
    let photo: HungWallPhoto
    let screen: CGSize
    let insets: EdgeInsets
    let decode: LargePhotoDecoder
    let onPress: TapAction
    let onRelease: TapAction
    let onClose: TapAction

    @State private var image: UIImage?
    /// A finger is on the photo (`ZoomablePhoto`) or on the words card.
    @State private var photoTouched = false
    @GestureState private var cardTouched = false
    @Environment(\.brand) private var brand
    @Environment(\.displayScale) private var displayScale

    var body: some View {
        ZStack(alignment: .topTrailing) {
            backdrop
            VStack(spacing: 0) {
                photoArea
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                if let words = photo.words {
                    RoomWordsCard(message: words, maxHeight: screen.height)
                        .frame(maxWidth: roomCardMaxWidth)
                        .padding(roomOuterPadding)
                        .contentShape(Rectangle())
                        .gesture(DragGesture(minimumDistance: 0).updating($cardTouched) { _, touched, _ in touched = true })
                }
            }
            .padding(.top, insets.top)
            .padding(.bottom, insets.bottom)
            .padding(.leading, insets.leading)
            .padding(.trailing, insets.trailing)
            FeltCloseButton(description: largePhotoCloseLabel, action: onClose)
                .padding(.top, insets.top + roomOuterPadding)
                .padding(.trailing, insets.trailing + roomOuterPadding)
        }
        .frame(width: screen.width, height: screen.height)
        .clipped()
        // Takes every touch, so nothing in the room under it reacts.
        .contentShape(Rectangle())
        .accessibilityElement(children: .contain)
        .accessibilityAction(.escape) { onClose() }
        .onChange(of: photoTouched || cardTouched) { _, touched in touched ? onPress() : onRelease() }
        .task(id: photo.id) { await load() }
    }

    /// The blurred copy behind the photo, veiled at night.
    private var backdrop: some View {
        ZStack {
            Palette.deepIndigo
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(width: screen.width, height: screen.height)
                    .clipped()
                    .blur(radius: largePhotoBackdropBlur, opaque: true)
            }
            if brand.isNight {
                Palette.nightVeil
            }
        }
        .frame(width: screen.width, height: screen.height)
        .accessibilityHidden(true)
    }

    @ViewBuilder
    private var photoArea: some View {
        if let image {
            ZoomablePhoto(image: image, veiled: brand.isNight) { touched in photoTouched = touched }
                .accessibilityElement()
                .accessibilityLabel(largePhotoLabel)
                .accessibilityAddTraits(.isImage)
        } else {
            Color.clear
                .accessibilityElement()
                .accessibilityLabel(largePhotoLabel)
        }
    }

    private func load() async {
        let width = Int(screen.width * displayScale)
        let height = Int(screen.height * displayScale)
        guard let decoded = await decode(photo.id, width, height), !Task.isCancelled else { return }
        image = UIImage(cgImage: decoded)
    }
}
