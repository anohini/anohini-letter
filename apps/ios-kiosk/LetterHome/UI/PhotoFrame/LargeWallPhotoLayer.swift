import KioskCore
import SwiftUI

/// VoiceOver: the wall frame while a photo hangs (owner, 2026-11-29).
let wallFramePhotoLabel = "Photo from the family, tap to see it large"
/// VoiceOver: the photo shown large, and what a tap on it does.
let largePhotoLabel = "Photo from the family, shown large"
let largePhotoCloseHint = "Tap to close the photo"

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
/// the room's felt card (`RoomWordsCard`) when it has words. At night the photo and its
/// backdrop are veiled like the room's photos (the card veils itself). Any touch starts the
/// timeout again (`onTouch`); a tap closes it (`onClose`), and so does VoiceOver's escape.
struct LargeWallPhotoLayer: View {
    let photo: HungWallPhoto
    let screen: CGSize
    let insets: EdgeInsets
    let decode: LargePhotoDecoder
    let onTouch: TapAction
    let onClose: TapAction

    @State private var image: UIImage?
    @Environment(\.brand) private var brand
    @Environment(\.displayScale) private var displayScale

    var body: some View {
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
            VStack(spacing: 0) {
                fittedPhoto
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                if let words = photo.words {
                    RoomWordsCard(message: words, maxHeight: screen.height)
                        .frame(maxWidth: roomCardMaxWidth)
                        .padding(roomOuterPadding)
                }
            }
            .padding(.top, insets.top)
            .padding(.bottom, insets.bottom)
            .padding(.leading, insets.leading)
            .padding(.trailing, insets.trailing)
        }
        .frame(width: screen.width, height: screen.height)
        .clipped()
        .contentShape(Rectangle())
        .simultaneousGesture(DragGesture(minimumDistance: 0).onChanged { _ in onTouch() })
        .onTapGesture { onClose() }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
        .accessibilityHint(largePhotoCloseHint)
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { onClose() }
        .accessibilityAction(.escape) { onClose() }
        .task(id: photo.id) { await load() }
    }

    @ViewBuilder
    private var fittedPhoto: some View {
        if let image {
            Image(uiImage: image)
                .resizable()
                .scaledToFit()
                .overlay {
                    if brand.isNight { Palette.nightVeil }
                }
        } else {
            Color.clear
        }
    }

    /// The label, and the family's words when it has them (VoiceOver reads it as one piece).
    private var accessibilityText: String {
        guard let words = photo.words else { return largePhotoLabel }
        let card = RoomCardMessage.family(words)
        return [largePhotoLabel, card.label, card.body].compactMap { $0 }.joined(separator: ". ")
    }

    private func load() async {
        let width = Int(screen.width * displayScale)
        let height = Int(screen.height * displayScale)
        guard let decoded = await decode(photo.id, width, height), !Task.isCancelled else { return }
        image = UIImage(cgImage: decoded)
    }
}
