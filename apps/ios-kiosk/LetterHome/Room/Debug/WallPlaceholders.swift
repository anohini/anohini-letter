import CoreGraphics

/// Debug builds can hang drawn sample pictures on the room's wall instead of the family's
/// photos (port of the Android debug build's `debugWallPictures`): on request ("Use sample
/// wall pictures", `-roomScript` `samples`) and in the room alone (`-roomOnly`), so
/// screenshots need not show a real photo. Several, so swaps show; landscape ones (cropped
/// to fill the frame) alternate with a portrait and a square one (shown whole on a mat).
enum WallPlaceholders {
    static func all() -> [(id: String, image: CGImage)] {
        [
            ("placeholder-day", scene(.day, width: 1_400, height: 1_000)),
            ("placeholder-portrait", scene(.day, width: 750, height: 1_000)),
            ("placeholder-sunset", scene(.sunset, width: 1_400, height: 1_000)),
            ("placeholder-square", scene(.sunset, width: 1_000, height: 1_000)),
        ].compactMap { id, image in image.map { (id: id, image: $0) } }
    }

    /// Colours of a placeholder landscape: sky top and bottom, sun, far and near hills, lake.
    struct Palette {
        let skyTop: CGColor
        let skyBottom: CGColor
        let sun: CGColor
        let farHills: CGColor
        let nearHills: CGColor
        let lake: CGColor

        static let day = Palette(
            skyTop: rgb(120, 180, 230), skyBottom: rgb(225, 238, 245), sun: rgb(250, 210, 90),
            farHills: rgb(130, 170, 120), nearHills: rgb(90, 145, 85), lake: rgb(110, 165, 205)
        )
        static let sunset = Palette(
            skyTop: rgb(120, 90, 160), skyBottom: rgb(250, 180, 120), sun: rgb(250, 120, 70),
            farHills: rgb(150, 110, 130), nearHills: rgb(90, 80, 110), lake: rgb(230, 150, 120)
        )
    }

    /// The scene at `width` x `height` (Android's `placeholderScene`): positions follow the
    /// picture's size; the sun, tree and house keep their shape (units of the short side / 1000).
    static func scene(_ palette: Palette, width: Int, height: Int) -> CGImage? {
        guard let context = CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ) else { return nil }
        // Draw in a top-left origin, y down, like Android's canvas.
        context.translateBy(x: 0, y: CGFloat(height))
        context.scaleBy(x: 1, y: -1)
        let w = CGFloat(width)
        let h = CGFloat(height)
        let u = min(w, h) / 1_000
        if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: [palette.skyTop, palette.skyBottom] as CFArray, locations: [0, 1]) {
            context.drawLinearGradient(gradient, start: .zero, end: CGPoint(x: 0, y: h * 0.6), options: [.drawsAfterEndLocation])
        }
        fillCircle(context, palette.sun, CGPoint(x: w * 0.78, y: h * 0.2), 80 * u)
        hill(context, palette.farHills, w, h, baseline: h * 0.55, amplitude: 140 * u)
        hill(context, palette.nearHills, w, h, baseline: h * 0.68, amplitude: 110 * u)
        context.setFillColor(palette.lake)
        context.fillEllipse(in: CGRect(x: w * 0.05, y: h * 0.78, width: w * 0.5, height: h * 0.17))
        tree(context, centreX: w * 0.71, crownY: h * 0.52, baseY: h * 0.75, u: u)
        house(context, centreX: w * 0.87, baseY: h * 0.74, u: u)
        return context.makeImage()
    }

    private static func rgb(_ r: CGFloat, _ g: CGFloat, _ b: CGFloat) -> CGColor {
        CGColor(srgbRed: r / 255, green: g / 255, blue: b / 255, alpha: 1)
    }

    private static func fillCircle(_ context: CGContext, _ color: CGColor, _ centre: CGPoint, _ radius: CGFloat) {
        context.setFillColor(color)
        context.fillEllipse(in: CGRect(x: centre.x - radius, y: centre.y - radius, width: radius * 2, height: radius * 2))
    }

    private static func tree(_ context: CGContext, centreX: CGFloat, crownY: CGFloat, baseY: CGFloat, u: CGFloat) {
        context.setFillColor(rgb(110, 80, 50))
        context.fill(CGRect(x: centreX - 14 * u, y: crownY + 30 * u, width: 28 * u, height: baseY - crownY - 30 * u))
        fillCircle(context, rgb(60, 120, 60), CGPoint(x: centreX, y: crownY), 70 * u)
    }

    private static func house(_ context: CGContext, centreX: CGFloat, baseY: CGFloat, u: CGFloat) {
        let wallTop = baseY - 120 * u
        context.setFillColor(rgb(240, 235, 220))
        context.fill(CGRect(x: centreX - 70 * u, y: wallTop, width: 140 * u, height: 120 * u))
        context.setFillColor(rgb(190, 80, 60))
        context.beginPath()
        context.move(to: CGPoint(x: centreX - 98 * u, y: wallTop))
        context.addLine(to: CGPoint(x: centreX, y: wallTop - 90 * u))
        context.addLine(to: CGPoint(x: centreX + 98 * u, y: wallTop))
        context.closePath()
        context.fillPath()
    }

    private static func hill(_ context: CGContext, _ color: CGColor, _ w: CGFloat, _ h: CGFloat, baseline: CGFloat, amplitude: CGFloat) {
        context.setFillColor(color)
        context.beginPath()
        context.move(to: CGPoint(x: 0, y: h))
        context.addLine(to: CGPoint(x: 0, y: baseline))
        context.addCurve(
            to: CGPoint(x: w * 0.75, y: baseline - amplitude * 0.6),
            control1: CGPoint(x: w * 0.25, y: baseline - amplitude),
            control2: CGPoint(x: w * 0.5, y: baseline + amplitude * 0.5)
        )
        context.addCurve(
            to: CGPoint(x: w, y: baseline),
            control1: CGPoint(x: w * 0.85, y: baseline - amplitude),
            control2: CGPoint(x: w * 0.95, y: baseline - amplitude * 0.2)
        )
        context.addLine(to: CGPoint(x: w, y: h))
        context.closePath()
        context.fillPath()
    }
}
