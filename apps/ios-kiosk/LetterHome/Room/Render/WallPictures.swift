import CoreGraphics
import KioskCore

/// A decoded wall picture for the renderer (`RoomStage.photos`): the photo, matted when it
/// is portrait or square. Immutable.
final class WallPicture: RoomPicture, @unchecked Sendable {
    let image: CGImage

    init(_ image: CGImage) {
        self.image = image
    }

    var pixelWidth: Int { image.width }
    var pixelHeight: Int { image.height }
}

/// `photo` ready for the wall frame's print of the shape `printAspect` (port of Android's
/// `matForWall`): portrait and square photos whole on a paper mat of the print's shape
/// (`matLayout`), so the renderer's centre crop keeps all of it; landscape photos (and sizes
/// `matLayout` declines) as they are, for the renderer to crop. Off the main thread.
func matForWall(_ photo: CGImage, printAspect: Float) -> CGImage {
    guard let layout = matLayout(photoWidth: photo.width, photoHeight: photo.height, printAspect: printAspect),
          let context = CGContext(
              data: nil,
              width: layout.width,
              height: layout.height,
              bitsPerComponent: 8,
              bytesPerRow: 0,
              space: CGColorSpaceCreateDeviceRGB(),
              bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
          )
    else { return photo }
    // CoreGraphics has y up: rectangles are flipped from the layout's top-left origin.
    func flipped(_ rect: MatRect, grownBy grow: Int = 0) -> CGRect {
        CGRect(
            x: rect.left - grow,
            y: layout.height - rect.bottom - grow,
            width: rect.width + 2 * grow,
            height: rect.height + 2 * grow
        )
    }
    context.setFillColor(cgColor(argb: matARGB))
    context.fill(CGRect(x: 0, y: 0, width: layout.width, height: layout.height))
    context.setFillColor(cgColor(argb: darken(matARGB, matBevelDarken)))
    context.fill(flipped(layout.photo, grownBy: layout.bevel))
    context.interpolationQuality = .high
    context.draw(photo, in: flipped(layout.photo))
    return context.makeImage() ?? photo
}

private func cgColor(argb: UInt32) -> CGColor {
    CGColor(
        srgbRed: CGFloat((argb >> 16) & 0xFF) / 255,
        green: CGFloat((argb >> 8) & 0xFF) / 255,
        blue: CGFloat(argb & 0xFF) / 255,
        alpha: CGFloat((argb >> 24) & 0xFF) / 255
    )
}
