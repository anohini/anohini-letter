import CoreGraphics
import Foundation
import ImageIO
import KioskCore

/// The wall-frame material the renderer draws with (port of Android's `loadRoomScenes`): the
/// tracked quads of the frame clips where they show the picture (not its back,
/// `Motion2WallFrame.pictureQuads`), the frame overlay and clean wall plates by day and by
/// night (build-wall-frame-overlay.py), the night photo tint (the night wall's colour ratio
/// over the picture), the hung frame's geometry, and the print's shape both passes crop the
/// wall photo to. Immutable once loaded.
struct RoomScenes: @unchecked Sendable {
    static let quadsFile = "ano_wall_frame_quads"
    static let hangClip = "ano_r18c_to_r19"

    let table: PhotoQuadTable
    let dayFrame: CGImage
    let dayWall: CGImage
    let nightFrame: CGImage
    let nightWall: CGImage
    let nightTint: [Float]
    let geometry: WallFrameGeometry
    let printAspect: Float

    /// Loads the scenes from the bundle (off the main thread); nil, with a warning, when
    /// something is missing (the video then plays without the wall frame).
    static func load() -> RoomScenes? {
        do {
            guard let csvURL = RoomBundle.resourceURL(quadsFile, "csv") else { throw RoomSceneError("no \(quadsFile).csv") }
            // Only where the quads show the picture: never on the back of the frame.
            let table = Motion2WallFrame.pictureQuads(try parsePhotoQuads(String(contentsOf: csvURL, encoding: .utf8)))
            let dayFrame = try image("ano_wall_frame")
            let dayWall = try image("ano_wall_frame_wall")
            let nightFrame = try image("ano_wall_frame_night")
            let nightWall = try image("ano_wall_frame_wall_night")
            let photoQuad = hungPhotoQuad(table, hangClip: hangClip)
            let nightTint = meanColourRatio(
                lit: argbPixels(nightWall),
                reference: argbPixels(dayWall),
                width: dayWall.width,
                area: Motion2WallFrame.holeInBox
            ) ?? [1, 1, 1]
            return RoomScenes(
                table: table,
                dayFrame: dayFrame,
                dayWall: dayWall,
                nightFrame: nightFrame,
                nightWall: nightWall,
                nightTint: nightTint,
                geometry: Motion2WallFrame.geometry(photoQuad: photoQuad),
                printAspect: printAspectOf(photoQuad)
            )
        } catch {
            RoomLog.room.warning("Room effects unavailable: \(error)")
            return nil
        }
    }

    private static func image(_ name: String) throws -> CGImage {
        guard let url = RoomBundle.resourceURL(name, "png"),
              let source = CGImageSourceCreateWithURL(url as CFURL, nil),
              let image = CGImageSourceCreateImageAtIndex(source, 0, nil)
        else { throw RoomSceneError("\(name).png did not decode") }
        return image
    }
}

struct RoomSceneError: Error, CustomStringConvertible {
    let description: String

    init(_ description: String) {
        self.description = description
    }
}

/// `image` as premultiplied RGBA bytes (row by row, no padding), the layout textures take.
func rgbaBytes(_ image: CGImage) -> [UInt8] {
    let width = image.width
    let height = image.height
    var bytes = [UInt8](repeating: 0, count: width * height * 4)
    bytes.withUnsafeMutableBytes { buffer in
        guard let context = CGContext(
            data: buffer.baseAddress,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: width * 4,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ) else { return }
        context.interpolationQuality = .high
        context.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
    }
    return bytes
}

/// `image`'s pixels as 0xAARRGGBB (for `meanColourRatio`).
private func argbPixels(_ image: CGImage) -> [UInt32] {
    let bytes = rgbaBytes(image)
    return stride(from: 0, to: bytes.count, by: 4).map { i in
        (UInt32(bytes[i + 3]) << 24) | (UInt32(bytes[i]) << 16) | (UInt32(bytes[i + 1]) << 8) | UInt32(bytes[i + 2])
    }
}
