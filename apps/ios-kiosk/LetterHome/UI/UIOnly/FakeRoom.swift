import AVFoundation
import KioskCore
import SwiftUI

/// A still stand-in for Ano's room in the UI-only launch: the first frame of one clip,
/// fitted to the width and aligned to the bottom under the room's wall colour, with the
/// empty wall frame where it hangs. Fake only: the room module owns the real geometry.
enum FakeRoomGeometry {
    /// The clips' size (already cropped of the ceiling trim).
    static let clip = CGSize(width: 724, height: 1_236)
    /// The wall frame's overlay box and the frame's outer edge, in clip pixels (Android's
    /// `Motion2WallFrame.PLATE_BOX` / `PLATE_FRAME` through `PlateMapping.toClip`).
    static let frameBox = clipRect(plate: CGRect(x: 87, y: 299, width: 794, height: 636))
    static let frameEdge = clipRect(plate: CGRect(x: 54, y: 294, width: 832, height: 637))
    static let dayWall = Color(BrandColor(hex: 0xECD4CC))
    static let nightWall = Color(BrandColor(hex: 0x392F4A))

    /// Where the clip sits on a screen of `size`: width-fitted, bottom-aligned.
    static func videoFrame(_ size: CGSize) -> CGRect {
        let height = size.width * clip.height / clip.width
        return CGRect(x: 0, y: size.height - height, width: size.width, height: height)
    }

    /// 8 pt above the wall frame's top (Android's `RoomVideoFrame.infoMaxBottom`).
    static func infoMaxBottom(_ size: CGSize) -> CGFloat {
        let video = videoFrame(size)
        return video.minY + video.height * frameEdge.minY / clip.height - 8
    }

    private static func clipRect(plate: CGRect) -> CGRect {
        let scaleX = clip.width / 941
        let scaleY = 1_284.0 / 1_672
        return CGRect(x: plate.minX * scaleX, y: plate.minY * scaleY - 48, width: plate.width * scaleX, height: plate.height * scaleY)
    }
}

struct FakeRoom: View {
    let night: Bool

    @State private var stills: [String: UIImage] = [:]

    private var clipName: String { night ? "ano_dnight_to_r17" : "ano_idle" }

    var body: some View {
        GeometryReader { geometry in
            let video = FakeRoomGeometry.videoFrame(geometry.size)
            let scale = video.width / FakeRoomGeometry.clip.width
            let box = FakeRoomGeometry.frameBox
            ZStack(alignment: .topLeading) {
                night ? FakeRoomGeometry.nightWall : FakeRoomGeometry.dayWall
                if let still = stills[clipName] {
                    Image(uiImage: still)
                        .resizable()
                        .frame(width: video.width, height: video.height)
                        .offset(x: video.minX, y: video.minY)
                }
                if let frame = AndroidAsset.image(night ? "ano_wall_frame_night" : "ano_wall_frame") {
                    Image(uiImage: frame)
                        .resizable()
                        .frame(width: box.width * scale, height: box.height * scale)
                        .offset(x: video.minX + box.minX * scale, y: video.minY + box.minY * scale)
                }
            }
        }
        .task(id: clipName) { await loadStill(clipName) }
    }

    private func loadStill(_ name: String) async {
        guard stills[name] == nil, let url = Bundle.main.url(forResource: name, withExtension: "mp4") else { return }
        let generator = AVAssetImageGenerator(asset: AVURLAsset(url: url))
        generator.appliesPreferredTrackTransform = true
        guard let still = try? await generator.image(at: .zero).image else { return }
        stills = stills.merging([name: UIImage(cgImage: still)]) { _, new in new }
    }
}
